/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.bridge.hooks.HookWanted;
import dev.xavier.stein.loader.api.event.CameraSetup;
import dev.xavier.stein.loader.api.event.ChunkLoaded;
import dev.xavier.stein.loader.api.event.ChunkUnloaded;
import dev.xavier.stein.loader.api.event.ClientTick;
import dev.xavier.stein.loader.api.event.DebugText;
import dev.xavier.stein.loader.api.event.EntityAdded;
import dev.xavier.stein.loader.api.event.EntityRemoved;
import dev.xavier.stein.loader.api.event.Event;
import dev.xavier.stein.loader.api.event.Events;
import dev.xavier.stein.loader.api.event.FrameStart;
import dev.xavier.stein.loader.api.event.HandDraw;
import dev.xavier.stein.loader.api.event.HitSlowdown;
import dev.xavier.stein.loader.api.event.HotbarSelect;
import dev.xavier.stein.loader.api.event.HudElementDraw;
import dev.xavier.stein.loader.api.event.HurtCamera;
import dev.xavier.stein.loader.api.event.InteractBlock;
import dev.xavier.stein.loader.api.event.KeyInput;
import dev.xavier.stein.loader.api.event.LivingUpdate;
import dev.xavier.stein.loader.api.event.MissPenalty;
import dev.xavier.stein.loader.api.event.MouseInput;
import dev.xavier.stein.loader.api.event.MouseLook;
import dev.xavier.stein.loader.api.event.MovementInput;
import dev.xavier.stein.loader.api.event.PacketIn;
import dev.xavier.stein.loader.api.event.PacketOut;
import dev.xavier.stein.loader.api.event.ParticleSpawn;
import dev.xavier.stein.loader.api.event.PlayerMove;
import dev.xavier.stein.loader.api.event.PluginMessage;
import dev.xavier.stein.loader.api.event.ScreenAction;
import dev.xavier.stein.loader.api.event.ScreenBackground;
import dev.xavier.stein.loader.api.event.ScreenInit;
import dev.xavier.stein.loader.api.event.ScreenKey;
import dev.xavier.stein.loader.api.event.ScreenMouse;
import dev.xavier.stein.loader.api.event.ScreenOpen;
import dev.xavier.stein.loader.api.event.SprintChange;
import dev.xavier.stein.loader.api.event.TitleReceived;
import dev.xavier.stein.loader.api.event.Tooltip;
import dev.xavier.stein.loader.api.event.TooltipDraw;
import dev.xavier.stein.loader.api.event.UseItem;
import dev.xavier.stein.loader.api.event.ViewBobbing;
import dev.xavier.stein.loader.api.event.spi.EventBus;
import dev.xavier.stein.loader.api.event.spi.EventHost;
import dev.xavier.stein.loader.render.LoaderRender;

/**
 * The Loader's side of the typed event dispatcher ({@link EventHost}): which mod owns a listener
 * (the instance index the per-mod times use), the per-mod accounting around each listener (F3's
 * times, the profiler, the HUD's render sessions), errors to the log, and the Bridge's hook flags
 * ({@link HookWanted}), on whenever a point has a listener.
 */
final class LoaderEventHost implements EventHost {

    static final EventBus BUS = EventBus.get();

    private final Loader loader;

    LoaderEventHost(Loader loader) {
        this.loader = loader;
    }

    // ---- owners ----

    @Override
    public int ownerOf(Class<?> caller) {
        if (ModTimes.current >= 0) {
            return ModTimes.current; // registered from one of the mod's own callbacks
        }
        // From elsewhere (another thread, a timer): the instance whose package holds the caller.
        if (caller != null) {
            String name = caller.getName();
            for (int i = 0; i < loader.instanceCount(); i++) {
                String pkg = loader.instancePackage(i);
                if (!pkg.isEmpty() && name.startsWith(pkg + ".")) {
                    return i;
                }
            }
        }
        return -1;
    }

    @Override
    public String ownerId(int owner) {
        return owner < 0 ? "" : ModTimes.owner(owner).id;
    }

    @Override
    public int priority(int owner) {
        return owner < 0 ? Events.DEFAULT_PRIORITY : ModTimes.owner(owner).priority();
    }

    // ---- accounting ----

    @Override
    public boolean profiling() {
        return ModProfile.active;
    }

    @Override
    public long enter(int owner, int flags) {
        if (owner < 0) {
            return 0L;
        }
        if ((flags & OWNED) != 0) {
            ModTimes.current = owner;
        }
        if ((flags & SESSION) != 0) {
            LoaderRender.INSTANCE.nextSession();
        }
        boolean profiled = ModProfile.active;
        if (profiled && (flags & DRAWS) != 0) {
            ModProfile.drawOwner = owner;
        }
        return (flags & TIMED) != 0 || profiled ? System.nanoTime() : 0L;
    }

    @Override
    public void exit(int owner, int flags, int profilerPhase, long start) {
        if (owner < 0) {
            return;
        }
        if ((flags & TIMED) != 0) {
            ModTimes.add(owner, profilerPhase, System.nanoTime() - start);
        } else if (ModProfile.active) {
            ModProfile.add(owner, profilerPhase, System.nanoTime() - start);
        }
    }

    @Override
    public void done(int flags) {
        ModTimes.current = -1;
        ModProfile.drawOwner = -1;
        if ((flags & SESSION) != 0) {
            LoaderRender.INSTANCE.nextSession();
        }
    }

    @Override
    public void failed(int owner, String event, Object listener, Throwable error) {
        String who = owner < 0 ? listener.getClass().getName() : ModTimes.owner(owner).id;
        loader.failLoader(who + " (" + event + ")", error);
    }

    // ---- the Bridge's hook flags ----

    @Override
    public void wanted(Class<?> type, boolean any) {
        flags();
    }

    /** Recomputes every hook flag from the listeners (rare: on registering and suspending). */
    static void flags() {
        HookWanted.tickStart = any(ClientTick.Start.class);
        HookWanted.frameStart = any(FrameStart.class);
        HookWanted.world = true; // the Loader itself follows the world (ServerLeft); rare
        HookWanted.chunks = any(ChunkLoaded.class) || any(ChunkUnloaded.class);
        HookWanted.entities = any(EntityAdded.class) || any(EntityRemoved.class);
        HookWanted.keyPre = any(KeyInput.Pre.class);
        HookWanted.mousePre = any(MouseInput.Pre.class);
        HookWanted.mouseLook = any(MouseLook.class);
        HookWanted.movementInput = any(MovementInput.class);
        HookWanted.hotbar = any(HotbarSelect.class);
        HookWanted.screenOpen = any(ScreenOpen.class);
        HookWanted.screenInitPre = any(ScreenInit.Pre.class);
        HookWanted.screenPost =
                any(ScreenKey.Post.class)
                        || any(ScreenMouse.Post.class)
                        || any(ScreenAction.Post.class);
        HookWanted.screenBackground =
                any(ScreenBackground.Pre.class) || any(ScreenBackground.Post.class);
        HookWanted.tooltip = any(Tooltip.class);
        HookWanted.tooltipDraw = any(TooltipDraw.Pre.class) || any(TooltipDraw.Post.class);
        HookWanted.debugLeft = any(DebugText.class);
        HookWanted.hudParts = any(HudElementDraw.Pre.class) || any(HudElementDraw.Post.class);
        HookWanted.title = any(TitleReceived.class);
        HookWanted.cameraSetup = any(CameraSetup.class);
        HookWanted.hurtCamera = any(HurtCamera.class);
        HookWanted.viewBobbing = any(ViewBobbing.class);
        HookWanted.handDraw = any(HandDraw.class);
        HookWanted.particles = any(ParticleSpawn.class);
        HookWanted.packetIn = any(PacketIn.class);
        HookWanted.packetOut = any(PacketOut.class) || any(PluginMessage.Out.class);
        HookWanted.interactBlock = any(InteractBlock.class);
        HookWanted.useItem = any(UseItem.class);
        HookWanted.livingUpdate =
                any(LivingUpdate.Pre.class)
                        || any(LivingUpdate.Post.class)
                        || any(SprintChange.class);
        HookWanted.missPenalty = any(MissPenalty.class);
        HookWanted.hitSlowdown = any(HitSlowdown.class);
        HookWanted.playerMove = any(PlayerMove.class);
    }

    private static boolean any(Class<? extends Event> type) {
        return BUS.any(type);
    }
}
