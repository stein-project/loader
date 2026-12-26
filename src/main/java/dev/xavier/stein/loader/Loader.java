/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.bridge.SteinBridge;
import dev.xavier.stein.bridge.core.Log;
import dev.xavier.stein.bridge.core.SteinLog;
import dev.xavier.stein.bridge.hooks.HookSink;
import dev.xavier.stein.loader.api.Option;
import dev.xavier.stein.loader.api.Page;
import dev.xavier.stein.loader.api.SteinMod;
import dev.xavier.stein.loader.api.event.BlockModelSelect;
import dev.xavier.stein.loader.api.event.PluginMessage;
import dev.xavier.stein.loader.api.spi.PanelState;
import dev.xavier.stein.loader.discord.RichPresence;
import dev.xavier.stein.loader.draw.LoaderDraw;
import dev.xavier.stein.loader.font.GameText;
import dev.xavier.stein.loader.gui.Discord;
import dev.xavier.stein.loader.hud.HudGrid;
import dev.xavier.stein.loader.perf.Performance;

import io.netty.buffer.ByteBuf;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C17PacketCustomPayload;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Stein Loader: loads the mods from the game's mods folder and hands them the events that come from
 * the bridge (dev.xavier.stein.bridge.hooks).
 *
 * <p>Enabled mods start in a class loader of their own, a child of the game's; those that bring
 * assets/ join the default resource packs before the first load. Enabling and disabling is stored
 * in config/steinloader.json and takes effect on the next start: a loaded class does not leave the
 * JVM.
 *
 * <p>Each mod runs isolated: an error in an event is logged (the first few times, with the stack)
 * and the game and the other mods carry on.
 *
 * <p>Written with MCP's readable names (the SDK's); the build translates them to the game's.
 */
public final class Loader extends LoaderHooks {

    public static final String VERSION = "0.2.4";

    /**
     * Minimum bridge version. The Loader uses what the bridge provides (the events, the Graphics,
     * the log), so a bridge older than this does not have everything it calls: instead of breaking
     * in the middle of a session, it loads no mod at all and writes the reason in the list.
     *
     * <p>It is the same agreement the mods have with it: each one asks for the minimum version of
     * what is below it. There is no longer an "API level" separate from the version: it was one
     * more number to remember to bump, and when it was not bumped the new mod got into the old
     * Loader and only broke later, while running.
     */
    public static final String MIN_BRIDGE = LoaderVersion.MIN_BRIDGE;

    /**
     * The version of the Bridge that is running. {@code SteinBridge.VERSION} is a constant, which
     * javac copies into this jar: read directly, it would be the version the Loader was built
     * against. A Bridge older than 0.1.20 has no {@code version()} (and is below {@link
     * #MIN_BRIDGE} anyway): "0".
     */
    public static String bridgeVersion() {
        return Versions.bridge();
    }

    private static Loader instance;

    private final List<ModInfo> all = new ArrayList<>();

    /** {@link #all} in the order the menu shows it (ModOrder), set once the folder is read. */
    private List<ModInfo> shown = all;

    private LoaderConfig config;

    private SteinMod[] mods = new SteinMod[0];

    /** Every instance, in the order of {@link #mods}, also while one is suspended there. */
    private SteinMod[] loadedMods = mods;

    /**
     * Stands in {@link #mods} for an instance that is off for now (the server, the player, a failed
     * mixin), so a change of state is seen once; the positions, which the per-mod times count by,
     * stay the same.
     */
    private static final SteinMod IDLE = new SteinMod() {};

    private int failures;

    public Loader() {
        instance = this;
    }

    /** The running Loader, or null if the game started without it. */
    public static Loader get() {
        return instance;
    }

    // ---- the event dispatcher ----

    /**
     * The Bridge hands over its own listeners (the Lens): they listen through the dispatcher at
     * {@code Events.LENS_PRIORITY}. Declined with a Bridge too old for this Loader: the Bridge then
     * calls every listener itself, and beforeStartGame says what is wrong.
     */
    @Override
    public boolean adopt(HookSink[] others) {
        if (!Versions.atLeast(bridgeVersion(), MIN_BRIDGE)) {
            return false;
        }
        BUS.host(new LoaderEventHost(this));
        LoaderEventHost.flags();
        AdoptedSinks.adopt(others);
        return true;
    }

    /** The failures of a mod's services (onPage, onSuspend/onResume): logged like a listener's. */
    void fail(SteinMod m, String event, Throwable e) {
        failLoader(m.getClass().getName() + "." + event, e);
    }

    // ---- startup ----

    @Override
    public void beforeStartGame() {
        // Before anything else: the Loader itself logs and reads its options through the Bridge's
        // core.Log and core.Opt, which an older Bridge does not have. Without this the game would
        // die later on a NoClassDefFoundError that says nothing about versions.
        if (!Versions.atLeast(bridgeVersion(), MIN_BRIDGE)) {
            throw new IllegalStateException(
                    "Stein Loader "
                            + VERSION
                            + " needs "
                            + SteinBridge.NAME
                            + " "
                            + MIN_BRIDGE
                            + " or newer (found "
                            + bridgeVersion()
                            + "): reinstall Stein Loader");
        }
        try {
            loadMods();
        } finally {
            // Also when loading failed: the Bridge's own listeners (the Lens) start here too.
            BUS.gameStarting();
        }
    }

    /** Reads the mods folder and starts the enabled mods (their constructors register them). */
    private void loadMods() {
        File gameDir = Minecraft.getMinecraft().mcDataDir;
        config = new LoaderConfig(new File(gameDir, "config/steinloader.json"));
        config.read();
        Remote.start(gameDir);

        all.add(
                ModInfo.builtIn(
                        "steinbridge",
                        SteinBridge.NAME,
                        bridgeVersion(),
                        SteinBridge.VENDOR,
                        "steinloader.builtin.bridge"));
        all.add(
                ModInfo.builtIn(
                        "steinloader",
                        "Stein Loader",
                        VERSION,
                        SteinBridge.VENDOR,
                        "steinloader.builtin.loader"));

        File dir = new File(gameDir, "mods");
        dir.mkdirs();
        ModLoading.Loaded loaded;
        Boot.Result boot = Boot.take();
        if (boot != null) {
            // The launch already read the folder and put the mods in the game's class loader,
            // with their mixins.
            all.addAll(boot.all());
            shown = ModOrder.forMenu(all);
            List<ModInfo> enabled = new ArrayList<>(boot.enabled());
            for (Iterator<ModInfo> it = enabled.iterator(); it.hasNext(); ) {
                ModInfo m = it.next();
                if (m.boot != null && m.boot.failed()) {
                    m.fail(m.boot.failureKey, m.boot.failureArgs);
                    Log.info("loader", m.id + " failed to load: " + m.boot.failureKey);
                    it.remove();
                }
            }
            loaded = ModLoading.instantiate(enabled, all, Loader.class.getClassLoader());
            MixinState.listen(this);
        } else {
            List<ModInfo> enabled = ModDiscovery.scanAndFilter(dir, all, config.disabled, VERSION);
            shown = ModOrder.forMenu(all);
            enabled = Dependencies.resolve(enabled, all);
            loaded = ModLoading.instantiate(enabled, all);
        }
        ModList.set(shown);
        mods = loaded.instances().toArray(new SteinMod[0]);
        loadedMods = mods.clone();
        ModTimes.init(loaded.owners().toArray(new ModInfo[0]));
        ModProfile.init(loadedMods, loaded.owners().toArray(new ModInfo[0]));
        ModLoading.addResourcePacks(loaded.packs());
        Log.info(
                "loader",
                "Stein Loader "
                        + VERSION
                        + ": "
                        + activeCount()
                        + " of "
                        + loadedCount()
                        + " active mod(s) ("
                        + dir
                        + ")");
    }

    // ---- for the menu ----

    /**
     * The game's parts first, then the mods that come with the Stein Client, then the others, each
     * group in file order (ModOrder).
     */
    public List<ModInfo> mods() {
        return Collections.unmodifiableList(shown);
    }

    /** The mod in the list with this id (the first, if repeated), or null. */
    ModInfo byId(String id) {
        return ModLoading.byId(all, id);
    }

    /** Enabled in the configuration (what applies on the next start). */
    public boolean isEnabled(ModInfo m) {
        return m.builtIn() || !config.disabled.contains(m.id);
    }

    public void setEnabled(ModInfo m, boolean on) {
        if (!m.builtIn() && (on ? config.disabled.remove(m.id) : config.disabled.add(m.id))) {
            config.save();
            if (m.state == ModInfo.State.LOADED) {
                // Running: it stops (or comes back) now, its mixin handlers too.
                if (on) {
                    localOff.remove(m.id);
                } else {
                    localOff.add(m.id);
                }
                applyOff();
                Log.info("loader", m.id + (on ? " enabled" : " disabled") + " now");
            } else {
                Log.info("loader", m.id + (on ? " enabled" : " disabled") + " from the next start");
            }
        }
    }

    /** Turned off by the player in this session, while still loaded. */
    public boolean offNow(ModInfo m) {
        return m.state == ModInfo.State.LOADED && localOff.contains(m.id);
    }

    /**
     * Turns a Stein log subject on or off (Log tab of the menu) and stores the choice. The file
     * opens on the first enabled subject and closes on the last one disabled, so turning on and off
     * during a session leaves one file at a time for which the log was on.
     */
    public void setDebugLog(SteinLog.Topic topic, boolean on) {
        SteinLog.enable(topic, on);
        config.save();
    }

    /**
     * The diagnostic flight recording (Log tab): starts or stops at once, with the game running,
     * and the choice is stored so the next session records from the start too.
     */
    public void setRecording(boolean on) {
        Diagnostics.setRecording(on);
        config.save();
    }

    /**
     * Stein's font in the mods' HUD (Appearance tab of the menu). Disabled, the HUD goes back to
     * Minecraft's font. Applies immediately, and the choice is stored.
     */
    public void setHudFont(boolean on) {
        GameText.hud = on;
        config.save();
        // The chat lines were wrapped measuring with the other font: redo.
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.ingameGUI != null) {
            mc.ingameGUI.getChatGUI().refreshChat();
        }
    }

    /** Writes the Loader's configuration file (also the Performance page's settings). */
    public void saveConfig() {
        config.save();
    }

    /** Did the Panel key already get the new default (Insert)? Once per installation. */
    public boolean panelKeySet() {
        return config.panelKeySet;
    }

    /** Records that the Panel key got its new default (saved at once). */
    public void panelKeySet(boolean done) {
        config.panelKeySet = done;
        config.save();
    }

    /** The id of the last Stein Labs notice the player closed (empty if none). */
    public String readNews() {
        return config.newsRead;
    }

    /** Marks the notice as read: it does not return on the next starts. */
    public void readNews(String id) {
        config.newsRead = id == null ? "" : id;
        config.save();
    }

    /** Some enable/disable change is waiting for the next start. */
    public boolean restartPending() {
        for (ModInfo m : all) {
            boolean running = m.state != ModInfo.State.DISABLED;
            boolean liveOff = m.state == ModInfo.State.LOADED && !isEnabled(m);
            if (!m.builtIn() && !liveOff && isEnabled(m) != running) {
                return true;
            }
        }
        return false;
    }

    /**
     * Mods from the folder that the Loader accepted (enabled or not); the refused ones appear in
     * the list, but do not count.
     */
    @Override
    public int loadedCount() {
        int n = 0;
        for (ModInfo m : all) {
            n += m.builtIn() || m.rejected() ? 0 : 1;
        }
        return n;
    }

    /** Mods running in this execution. */
    @Override
    public int activeCount() {
        int n = 0;
        for (ModInfo m : all) {
            n += m.state == ModInfo.State.LOADED ? 1 : 0;
        }
        return n;
    }

    /**
     * The Panel's pages: one per mod that filled in its own. What belongs to the screen does not go
     * in: enabling, moving and configuring an element is done by looking at the screen, in the
     * editor (right Shift), and not in a list of names.
     *
     * <p>Built on every opening: the mod describes on the spot, so the values are fresh.
     */
    public List<Page> pages() {
        checkModUpdates();
        List<Page> out = new ArrayList<>();
        for (ModInfo m : shown) {
            if (ServerControl.isSuspended(m)) {
                continue;
            }
            for (Object entry : m.instances) {
                SteinMod instance = (SteinMod) entry;
                Page page = new Page(m.name);
                try {
                    instance.onPage(page);
                } catch (Throwable e) {
                    fail(instance, "onPage", e);
                    continue;
                }
                if (!PanelState.isEmpty(page)) {
                    updateNotice(page, m);
                    out.add(page);
                }
            }
        }
        // Stein's Performance page is not here: it opens from the Loader menu (Esc), so the Panel
        // holds only the mods.
        return out;
    }

    /** Looks for newer versions of the mods, once per session (ModUpdates). */
    public void checkModUpdates() {
        ModUpdates.check(all);
    }

    /** A line at the end of the mod's page when a newer version is out. */
    private static void updateNotice(Page page, ModInfo m) {
        ModUpdates.Update u = ModView.update(m);
        if (u != null) {
            page.section(I18n.format("steinloader.mod.updateTitle"));
            page.option(Option.action(ModView.updateText(m), "", () -> Discord.open(u.url)));
        }
    }

    /**
     * Turns these mods (by id) off for the current server and the others back on: their events stop
     * ({@link #IDLE}), and their HUD elements and keys leave the game. A mod hears it through
     * onSuspend and onResume, for what the Loader does not see.
     */
    void suspend(Set<String> ids) {
        serverOff = ids;
        applyOff();
    }

    /** Off by the server ({@link #suspend}). */
    private Set<String> serverOff = Collections.emptySet();

    /**
     * Off in this session without a restart: turned off by the player, or a mixin handler of the
     * mod threw.
     */
    private final Set<String> localOff = new java.util.HashSet<>();

    /** Mods whose mixin handler failed, reported from any thread; handled on the next tick. */
    private final java.util.Queue<String> mixinFailures =
            new java.util.concurrent.ConcurrentLinkedQueue<>();

    /** A mixin handler of the mod threw (any thread): the mod stops on the next tick. */
    void mixinFailed(String id, Throwable error) {
        mixinFailures.add(id + "\n" + error);
    }

    private void takeMixinFailures() {
        for (String f; (f = mixinFailures.poll()) != null; ) {
            int nl = f.indexOf('\n');
            ModInfo m = byId(f.substring(0, nl));
            if (m != null) {
                m.fail("steinloader.fail.mixinHandler", f.substring(nl + 1));
                localOff.add(m.id);
            }
        }
        applyOff();
    }

    /**
     * Applies what is off now (the server's list plus the local one): events, HUD elements, keys
     * and mixin handlers.
     */
    private void applyOff() {
        Set<String> ids = new java.util.HashSet<>(serverOff);
        ids.addAll(localOff);
        for (ModInfo m : all) {
            if (m.hasMixins()) {
                dev.xavier.stein.loader.mixin.Guard.suspend(m.id, ids.contains(m.id));
            }
        }
        SteinMod[] was = mods.clone();
        for (int i = 0; i < mods.length; i++) {
            mods[i] = ids.contains(ModTimes.owner(i).id) ? IDLE : loadedMods[i];
        }
        Set<String> wasOff = Owners.off();
        Owners.off(ids);
        BUS.suspend(ids); // their listeners stop with them
        int rebuilt = LoaderDraw.chunkRebuilds();
        LoaderDraw.suspend(); // and their drawing descriptions
        if (LoaderDraw.chunkRebuilds() == rebuilt) { // the block rules did not rebuild them yet
            rebuildChunksIfModels(wasOff, ids);
        }
        BlockMarks.off(wasOff, ids); // the blocks they marked through the older hook
        HudGrid.hide(e -> ModTimes.isOwnedBy(e, ids));
        GameOps.parkKeys(ids);
        // Last: a mod that is told sees the game already the way it will stay.
        for (int i = 0; i < mods.length; i++) {
            if (mods[i] == was[i]) {
                continue;
            }
            try {
                if (mods[i] == IDLE) {
                    loadedMods[i].onSuspend();
                } else {
                    loadedMods[i].onResume();
                }
            } catch (Throwable e) {
                fail(loadedMods[i], "onSuspend/onResume", e);
            }
        }
    }

    /**
     * A mod with BlockModelSelect listeners went off or came back: the loaded chunks keep the
     * models they were built with, so they are built again without (or with) it.
     */
    private static void rebuildChunksIfModels(Set<String> wasOff, Set<String> off) {
        for (String l : BUS.listeners(BlockModelSelect.class)) {
            String owner = l.substring(0, l.lastIndexOf(':'));
            if (wasOff.contains(owner) != off.contains(owner)) {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc != null && mc.renderGlobal != null && mc.theWorld != null) {
                    mc.renderGlobal.loadRenderers();
                }
                return;
            }
        }
    }

    /** The mod's configuration screen (GuiScreen), or null. */
    public Object configScreen(ModInfo m, Object parent) {
        try {
            return ModView.configScreen(m, parent);
        } catch (Throwable e) {
            failLoader("configScreen of " + m.id, e);
            return null;
        }
    }

    // ---- events ----

    @Override
    void failLoader(String where, Throwable e) {
        if (failures++ < 20) {
            Log.error("loader", "error in " + where, e);
        }
    }

    @Override
    public void afterStartGame() {
        // The network thread group is created on the first connection, without a lock
        // (LazyLoadBase). The server list pings every server at the same time, and all but the
        // first found the group still empty ("Can't connect to server" the first time the list
        // opened). Created here, on the game thread, it already exists. This used to live in the
        // Connect mod, and with that mod disabled the defect came back.
        try {
            NetworkManager.CLIENT_NIO_EVENTLOOP.getValue();
        } catch (Throwable e) {
            failLoader("network", e);
        }
        Accounts.start();
        GpuInfo.write(Minecraft.getMinecraft().mcDataDir);
        // GameStopping: a single shutdown hook (thread) for every listener; each mod used to add
        // its own.
        // The HUD layout's change still due is saved after them, with the game already stopped.
        Runtime.getRuntime()
                .addShutdownHook(
                        new Thread(
                                () -> {
                                    BUS.gameStopping();
                                    HudGrid.saveDue();
                                },
                                "stein-mods-shutdown"));
        // Stein's font in the mods' HUD (the option has already been read from the configuration).
        try {
            GameText.install();
        } catch (Throwable e) {
            failLoader("font", e);
        }
        // The HUD grid before the mods, which register their elements in GameStarted.
        try {
            HudGrid.start();
        } catch (Throwable e) {
            failLoader("HUD grid", e);
        }
        try {
            Performance.start();
        } catch (Throwable e) {
            failLoader("Performance", e);
        }
        BUS.gameStarted();
        // A mod that fell halfway may have left a key created without registration: the Controls
        // screen would break.
        try {
            KeyGuard.reconcile();
        } catch (Throwable e) {
            failLoader("key check", e);
        }
    }

    /**
     * The id of the mod whose entry is this instance's class (works already in its constructor).
     */
    String modIdOf(Object instance) {
        String cls = instance.getClass().getName();
        for (ModInfo m : mods()) {
            if (m.entries != null && m.entries.contains(cls)) {
                return m.id;
            }
        }
        return null;
    }

    @Override
    public void tickStart() {
        BUS.clientTickStart();
    }

    @Override
    public void tickEnd() {
        if (!mixinFailures.isEmpty()) {
            takeMixinFailures();
        }
        if (leaving) {
            serverLeft(null);
        }
        BUS.clientTickEnd();
        boolean profiled = ModProfile.active;
        long t = profiled ? System.nanoTime() : 0L;
        GameTasks.run(this);
        ServerControl.tick(this);
        try {
            HudGrid.tick();
        } catch (Throwable e) {
            failLoader("HUD grid", e);
        }
        try {
            Performance.tick();
        } catch (Throwable e) {
            failLoader("Performance", e);
        }
        try {
            RichPresence.tick();
        } catch (Throwable e) {
            failLoader("Discord", e);
        }
        try {
            Latency.tick();
        } catch (Throwable e) {
            failLoader("server ping", e);
        }
        KeyGuard.tick();
        if (profiled && ModProfile.active) {
            ModProfile.loader(System.nanoTime() - t);
        }
    }

    @Override
    public void frameStart() {
        BUS.frameStart();
    }

    @Override
    public void frameEnd() {
        if (ModProfile.active) {
            ModProfile.frame();
        }
        BUS.frameEnd();
    }

    // ---- connection ----

    /** Joined a server or a world and not yet announced as left. */
    private boolean connected;

    /**
     * The world went away while connected: ServerLeft is due (with the reason, if a screen has it).
     */
    private boolean leaving;

    @Override
    public void joinGame() {
        ServerOps.lastServer = ServerOps.serverAddress();
        if (!ServerOps.lastServer.isEmpty()) {
            GameOps.connecting = ServerOps.lastServer; // also when joining through the command line
        }
        ServerControl.joined(this, ServerOps.lastServer);
        connected = true;
        leaving = false;
        BUS.serverJoined(ServerOps.lastServer);
        // Whoever is on the other side has the right to know what this client has loaded.
        try {
            ServerReport.announce(this);
        } catch (Throwable e) {
            failLoader("server notice", e);
        }
    }

    /** The connecting screen opened (GameOps.guiInit). */
    void connecting(String address) {
        BUS.serverConnecting(address);
    }

    /** The disconnect screen opened (GameOps.guiInit, before its ScreenInit.Post). */
    void disconnected(String address, String reason) {
        connected = false;
        leaving = false;
        BUS.serverLeft(address, reason == null ? "" : reason);
    }

    /** Left without a disconnect screen: announced on the tick after the world went away. */
    private void serverLeft(String reason) {
        leaving = false;
        if (connected) {
            connected = false;
            BUS.serverLeft(GameOps.connecting, reason);
        }
    }

    @Override
    public void worldChanged(Object previous, Object world) {
        if (world == null && connected) {
            leaving = true; // a disconnect screen opening right after gives the reason
        }
        BUS.worldChanged((WorldClient) previous, (WorldClient) world);
    }

    @Override
    public void customPayload(String channel, byte[] data) {
        ServerControl.received(channel, data);
        BUS.pluginMessageIn(channel, data);
    }

    @Override
    public boolean packetIn(Object packet) {
        return BUS.packetIn((Packet<?>) packet);
    }

    @Override
    public Object packetOut(Object packet) {
        if (packet instanceof C17PacketCustomPayload p && BUS.any(PluginMessage.Out.class)) {
            ByteBuf buf = p.getBufferData();
            byte[] data = new byte[buf.readableBytes()];
            buf.getBytes(buf.readerIndex(), data); // a copy: the packet still sends its own
            if (BUS.pluginMessageOut(p.getChannelName(), data)) {
                return null;
            }
        }
        return BUS.packetOut((Packet<?>) packet);
    }
}
