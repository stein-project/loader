/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.bridge.core.Log;
import dev.xavier.stein.bridge.hooks.GameHooks;
import dev.xavier.stein.bridge.hooks.HookSink;
import dev.xavier.stein.loader.api.event.ArmorTexture;
import dev.xavier.stein.loader.api.event.AtlasStitch;
import dev.xavier.stein.loader.api.event.BlockModelSelect;
import dev.xavier.stein.loader.api.event.Event;
import dev.xavier.stein.loader.api.event.EventListener;
import dev.xavier.stein.loader.api.event.Events;
import dev.xavier.stein.loader.api.event.FovCompute;
import dev.xavier.stein.loader.api.event.FovFactor;
import dev.xavier.stein.loader.api.event.GameStarted;
import dev.xavier.stein.loader.api.event.GameStarting;
import dev.xavier.stein.loader.api.event.ItemModelSelect;
import dev.xavier.stein.loader.api.event.MouseWheel;
import dev.xavier.stein.loader.api.event.ResourcesReloaded;
import dev.xavier.stein.loader.api.event.ScreenDraw;
import dev.xavier.stein.loader.api.event.ScreenInit;

import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.ResourceLocation;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The Bridge's own listeners (the Lens) as "system mods" on the typed events (D23): every hook the
 * listener implements becomes a listener of the matching event at {@link Events#LENS_PRIORITY},
 * through the same dispatcher as the mods, so a mod's order relative to the Lens is defined by
 * priority instead of by the classpath. Without the Loader, the Bridge calls the Lens directly.
 */
final class AdoptedSinks {

    /** The owner id of the Bridge's listeners (never suspended). */
    static final String OWNER = "steinbridge";

    private AdoptedSinks() {}

    /** Registers the listeners of each sink. */
    static void adopt(HookSink[] sinks) {
        for (HookSink s : sinks) {
            Set<String> done = new HashSet<>();
            register(s, done);
            warnUnmapped(s, done);
            Log.info(
                    "loader",
                    ((Object) s).getClass().getName() + " listens through the event dispatcher");
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void register(HookSink s, Set<String> done) {
        Class<?> o = Object.class;
        Class<?> f = float.class;
        Class<?> n = int.class;
        on(s, done, "beforeStartGame", GameStarting.class, e -> s.beforeStartGame());
        on(s, done, "afterStartGame", GameStarted.class, e -> s.afterStartGame());
        on(s, done, "textureStitch", AtlasStitch.class, e -> s.textureStitch(e.textureMap()), o);
        on(s, done, "modelsReloaded", ResourcesReloaded.class, e -> s.modelsReloaded());
        on(
                s,
                done,
                "itemModel",
                ItemModelSelect.class,
                e -> {
                    if (s.itemModel(e.stack(), e.model()) instanceof IBakedModel m) {
                        e.model(m);
                    }
                },
                o,
                o);
        on(
                s,
                done,
                "armorTexture",
                ArmorTexture.class,
                e -> {
                    Object r = s.armorTexture(e.stack(), e.layer(), e.overlay(), e.texture());
                    if (r instanceof ResourceLocation loc) {
                        e.texture(loc);
                    }
                },
                o,
                n,
                String.class,
                o);
        on(
                s,
                done,
                "blockModel",
                BlockModelSelect.class,
                e -> {
                    Object r = s.blockModel(e.world(), e.state(), e.pos(), e.model());
                    if (r == GameHooks.NO_BLOCK_MODEL) {
                        e.hide();
                    } else if (r instanceof IBakedModel m) {
                        e.model(m);
                    }
                },
                o,
                o,
                o,
                o);
        on(s, done, "fovModifier", FovFactor.class, e -> e.factor(s.fovModifier(e.factor())), f);
        on(
                s,
                done,
                "fov",
                FovCompute.class,
                e -> e.fov(s.fov(e.fov(), e.partialTicks(), e.useFovSetting())),
                f,
                f,
                boolean.class);
        on(
                s,
                done,
                "mouseWheel",
                MouseWheel.class,
                e -> {
                    if (s.mouseWheel(e.wheel())) {
                        e.cancel();
                    }
                },
                n);
        on(
                s,
                done,
                "guiInit",
                ScreenInit.Post.class,
                e -> s.guiInit(e.screen(), (List<Object>) (List) e.buttons()),
                o,
                List.class);
        on(
                s,
                done,
                "beforeDrawScreen",
                ScreenDraw.Pre.class,
                e -> s.beforeDrawScreen(e.screen(), e.mouseX(), e.mouseY(), e.partialTicks()),
                o,
                n,
                n,
                f);
        on(
                s,
                done,
                "afterDrawScreen",
                ScreenDraw.Post.class,
                e -> s.afterDrawScreen(e.screen(), e.mouseX(), e.mouseY(), e.partialTicks()),
                o,
                n,
                n,
                f);
    }

    private static <E extends Event> void on(
            HookSink s,
            Set<String> done,
            String method,
            Class<E> type,
            EventListener<? super E> listener,
            Class<?>... params) {
        done.add(method);
        if (Overrides.overrides(s, HookSink.class, method, params)) {
            LoaderEventHost.BUS.register(type, listener, Events.LENS_PRIORITY, -1, OWNER);
        }
    }

    /** A hook the listener implements that has no event here would silently stop: say so. */
    private static void warnUnmapped(HookSink s, Set<String> done) {
        for (Method m : HookSink.class.getMethods()) {
            if (m.isDefault()
                    && !Modifier.isStatic(m.getModifiers())
                    && !done.contains(m.getName())
                    && Overrides.overrides(s, HookSink.class, m.getName(), m.getParameterTypes())) {
                Log.info(
                        "loader",
                        ((Object) s).getClass().getName()
                                + "."
                                + m.getName()
                                + " has no event and is not called with the Loader installed");
            }
        }
    }
}
