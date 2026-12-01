/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.eventtest;

import dev.xavier.stein.loader.api.ModContext;
import dev.xavier.stein.loader.api.Profiler;
import dev.xavier.stein.loader.api.SteinMod;
import dev.xavier.stein.loader.api.event.AttackEntity;
import dev.xavier.stein.loader.api.event.ChatReceived;
import dev.xavier.stein.loader.api.event.ChunkLoaded;
import dev.xavier.stein.loader.api.event.ChunkUnloaded;
import dev.xavier.stein.loader.api.event.ClientTick;
import dev.xavier.stein.loader.api.event.DebugText;
import dev.xavier.stein.loader.api.event.EntityAdded;
import dev.xavier.stein.loader.api.event.EntityRemoved;
import dev.xavier.stein.loader.api.event.Event;
import dev.xavier.stein.loader.api.event.EventListener;
import dev.xavier.stein.loader.api.event.Events;
import dev.xavier.stein.loader.api.event.FovCompute;
import dev.xavier.stein.loader.api.event.FrameEnd;
import dev.xavier.stein.loader.api.event.FrameStart;
import dev.xavier.stein.loader.api.event.GameStarted;
import dev.xavier.stein.loader.api.event.HotbarSelect;
import dev.xavier.stein.loader.api.event.HudDraw;
import dev.xavier.stein.loader.api.event.HudElementDraw;
import dev.xavier.stein.loader.api.event.KeyInput;
import dev.xavier.stein.loader.api.event.LivingUpdate;
import dev.xavier.stein.loader.api.event.MainMenuBranding;
import dev.xavier.stein.loader.api.event.MouseInput;
import dev.xavier.stein.loader.api.event.MouseLook;
import dev.xavier.stein.loader.api.event.MovementInput;
import dev.xavier.stein.loader.api.event.NameLabelText;
import dev.xavier.stein.loader.api.event.PacketIn;
import dev.xavier.stein.loader.api.event.PacketOut;
import dev.xavier.stein.loader.api.event.ParticleSpawn;
import dev.xavier.stein.loader.api.event.ResourcesReloaded;
import dev.xavier.stein.loader.api.event.ScreenBackground;
import dev.xavier.stein.loader.api.event.ScreenDraw;
import dev.xavier.stein.loader.api.event.ScreenInit;
import dev.xavier.stein.loader.api.event.ScreenOpen;
import dev.xavier.stein.loader.api.event.ServerJoined;
import dev.xavier.stein.loader.api.event.SoundPlay;
import dev.xavier.stein.loader.api.event.SprintChange;
import dev.xavier.stein.loader.api.event.Tooltip;
import dev.xavier.stein.loader.api.event.TooltipDraw;
import dev.xavier.stein.loader.api.event.WorldChanged;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Test mod for the typed events (does not go to the player; the Loader build assembles it into
 * build/test-mods). Listens to a broad sample of the catalog, counting each firing, and changes
 * only what shows it worked without changing play: a line in every item tooltip, a line in F3 and
 * one under the title screen's version. Every 5 seconds the counts go to the console as {@code
 * [eventtest]} lines.
 *
 * <p>Registered in the mod's constructor (the Loader knows whose they are) and one in GameStarted,
 * at a priority of its own.
 *
 * <p>With {@code -Deventtest.profile=true} it asks for the per-mod profiler and prints every mod's
 * cost with each report ({@code [eventtest] cost} lines: whose time is whose). With {@code
 * -Deventtest.suspend=<mod id>} it turns that mod off {@value #OFF_AT_S} s after the game started
 * and back on {@value #ON_AT_S} s after, as the player does in the menu (the mod's listeners and
 * drawing must stop and come back).
 */
public final class EventTest implements SteinMod {

    private static final long REPORT_NS = 5_000_000_000L;
    private static final boolean PROFILE = Boolean.getBoolean("eventtest.profile");
    private static final String SUSPEND = System.getProperty("eventtest.suspend");
    private static final int OFF_AT_S = 30;
    private static final int ON_AT_S = 50;
    private static final long NS_PER_S = 1_000_000_000L;

    private long startedAt;
    private int suspendStep;

    private final Map<String, AtomicLong> counts = new ConcurrentHashMap<>();
    private long last = System.nanoTime();

    public EventTest() {
        count(ClientTick.Start.class, "tickStart");
        Events.on(ClientTick.End.class, e -> tick());
        count(FrameStart.class, "frameStart");
        count(FrameEnd.class, "frameEnd");
        count(ResourcesReloaded.class, "resources");
        count(WorldChanged.class, "worldChanged");
        count(ChunkLoaded.class, "chunkLoaded");
        count(ChunkUnloaded.class, "chunkUnloaded");
        count(EntityAdded.class, "entityAdded");
        count(EntityRemoved.class, "entityRemoved");
        count(KeyInput.Pre.class, "keyPre");
        count(KeyInput.Post.class, "keyPost");
        count(MouseInput.Pre.class, "mousePre");
        count(MouseInput.Post.class, "mousePost");
        count(MouseLook.class, "mouseLook");
        count(MovementInput.class, "movementInput");
        count(HotbarSelect.class, "hotbar");
        count(ScreenOpen.class, "screenOpen");
        count(ScreenInit.Pre.class, "screenInitPre");
        count(ScreenInit.Post.class, "screenInitPost");
        count(ScreenDraw.Post.class, "screenDraw");
        count(ScreenBackground.Pre.class, "background");
        count(TooltipDraw.Post.class, "tooltipDraw");
        count(HudDraw.UnderGrid.class, "hud");
        count(ChatReceived.class, "chat");
        count(FovCompute.class, "fov");
        count(SoundPlay.class, "sound");
        count(ParticleSpawn.class, "particle");
        count(NameLabelText.class, "nameLabel");
        count(PacketIn.class, "packetIn");
        count(PacketOut.class, "packetOut");
        count(AttackEntity.class, "attack");
        count(LivingUpdate.Pre.class, "livingPre");
        count(LivingUpdate.Post.class, "livingPost");
        count(SprintChange.class, "sprint");
        count(ServerJoined.class, "joined");
        Events.on(HudElementDraw.Pre.class, e -> add("hud." + e.element()));
        Events.on(Tooltip.class, e -> e.lines().add("\u00a77[eventtest]"));
        Events.on(DebugText.class, e -> e.lines().add("[eventtest] " + e.side()));
        Events.on(MainMenuBranding.class, e -> e.lines().add("Event Test"));
        Events.on(
                GameStarted.class,
                500,
                e -> {
                    System.out.println("[eventtest] started, priority 500 listener");
                    startedAt = System.nanoTime();
                    if (PROFILE) {
                        Profiler.measure(ModContext.of(this), true);
                    }
                });
    }

    private <E extends Event> void count(Class<E> type, String name) {
        EventListener<E> l = e -> add(name);
        Events.on(type, l);
    }

    private void add(String name) {
        counts.computeIfAbsent(name, k -> new AtomicLong()).incrementAndGet();
    }

    private void tick() {
        add("tickEnd");
        long now = System.nanoTime();
        suspendStep(now);
        if (now - last < REPORT_NS) {
            return;
        }
        last = now;
        StringBuilder sb = new StringBuilder("[eventtest]");
        for (Map.Entry<String, AtomicLong> e : new TreeMap<>(counts).entrySet()) {
            sb.append(' ').append(e.getKey()).append('=').append(e.getValue().get());
        }
        System.out.println(sb);
        if (PROFILE) {
            costs();
        }
    }

    /** Every mod's cost in the profiler's last window. */
    private static void costs() {
        Profiler.Snapshot s = Profiler.snapshot();
        if (s == null) {
            return;
        }
        for (Profiler.ModCost m : s.mods) {
            System.out.printf(
                    "[eventtest] cost %s total %.4f ms world %.4f hooks %.4f tick %.4f draws %.1f%n",
                    m.id,
                    m.totalAvgMs,
                    m.avg(Profiler.Phase.WORLD),
                    m.avg(Profiler.Phase.HOOKS),
                    m.avg(Profiler.Phase.TICK),
                    m.drawsPerFrame);
        }
    }

    /** Turns {@link #SUSPEND} off and back on, through the Loader's menu call (test only). */
    private void suspendStep(long now) {
        if (SUSPEND == null || startedAt == 0L || suspendStep > 1) {
            return;
        }
        long s = (now - startedAt) / NS_PER_S;
        if (suspendStep == 0 && s >= OFF_AT_S) {
            suspendStep = 1;
            setEnabled(SUSPEND, false);
        } else if (suspendStep == 1 && s >= ON_AT_S) {
            suspendStep = 2;
            setEnabled(SUSPEND, true);
        }
    }

    private static void setEnabled(String id, boolean on) {
        try {
            Class<?> loaderClass = Class.forName("dev.xavier.stein.loader.Loader");
            Object loader = loaderClass.getMethod("get").invoke(null);
            for (Object m : (java.util.List<?>) loaderClass.getMethod("mods").invoke(loader)) {
                if (id.equals(m.getClass().getField("id").get(m))) {
                    loaderClass
                            .getMethod("setEnabled", m.getClass(), boolean.class)
                            .invoke(loader, m, on);
                    System.out.println("[eventtest] " + id + (on ? " on" : " off"));
                }
            }
        } catch (ReflectiveOperationException e) {
            System.out.println("[eventtest] could not switch " + id + ": " + e);
        }
    }
}
