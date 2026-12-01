/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.bridge.hooks.GameHooks;
import dev.xavier.stein.loader.api.SteinMod;
import dev.xavier.stein.loader.api.draw.EntityAppearance;
import dev.xavier.stein.loader.api.draw.WorldDraw;
import dev.xavier.stein.loader.api.event.ArmorTexture;
import dev.xavier.stein.loader.api.event.AtlasStitch;
import dev.xavier.stein.loader.api.event.AttackEntity;
import dev.xavier.stein.loader.api.event.BlockModelSelect;
import dev.xavier.stein.loader.api.event.ChatClick;
import dev.xavier.stein.loader.api.event.ChatLineAdded;
import dev.xavier.stein.loader.api.event.ChatReceived;
import dev.xavier.stein.loader.api.event.ChatRowDraw;
import dev.xavier.stein.loader.api.event.ChatSend;
import dev.xavier.stein.loader.api.event.ClientTick;
import dev.xavier.stein.loader.api.event.EntityDeath;
import dev.xavier.stein.loader.api.event.EntityHurt;
import dev.xavier.stein.loader.api.event.Event;
import dev.xavier.stein.loader.api.event.EventListener;
import dev.xavier.stein.loader.api.event.FovCompute;
import dev.xavier.stein.loader.api.event.FovFactor;
import dev.xavier.stein.loader.api.event.GameHitboxDraw;
import dev.xavier.stein.loader.api.event.GameStarted;
import dev.xavier.stein.loader.api.event.GameStarting;
import dev.xavier.stein.loader.api.event.GameStopping;
import dev.xavier.stein.loader.api.event.HealthChanged;
import dev.xavier.stein.loader.api.event.HudDraw;
import dev.xavier.stein.loader.api.event.InteractEntity;
import dev.xavier.stein.loader.api.event.ItemModelSelect;
import dev.xavier.stein.loader.api.event.KeyInput;
import dev.xavier.stein.loader.api.event.MouseInput;
import dev.xavier.stein.loader.api.event.NameLabelText;
import dev.xavier.stein.loader.api.event.PlayerListDraw;
import dev.xavier.stein.loader.api.event.PlayerListName;
import dev.xavier.stein.loader.api.event.PluginMessage;
import dev.xavier.stein.loader.api.event.ResourcesReloaded;
import dev.xavier.stein.loader.api.event.ScreenAction;
import dev.xavier.stein.loader.api.event.ScreenDraw;
import dev.xavier.stein.loader.api.event.ScreenInit;
import dev.xavier.stein.loader.api.event.ScreenKey;
import dev.xavier.stein.loader.api.event.ScreenMouse;
import dev.xavier.stein.loader.api.event.ServerJoined;
import dev.xavier.stein.loader.api.event.ServerLeft;
import dev.xavier.stein.loader.api.event.SlotChanged;
import dev.xavier.stein.loader.api.event.SoundPlay;
import dev.xavier.stein.loader.api.event.WindowClick;
import dev.xavier.stein.loader.api.event.WindowItems;
import dev.xavier.stein.loader.render.LoaderRender;

import net.minecraft.client.audio.ISound;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * The older {@code SteinMod} callbacks on top of the typed events: for every callback a mod
 * overrides, one listener of the matching event (or drawing description), at the mod's priority and
 * owned by the mod, that calls the callback and maps its answer onto the event's contract. A mod
 * that overrides nothing costs nothing.
 *
 * <p>Not events: {@code configScreen} and {@code onPage} (declarations), {@code onSuspend} and
 * {@code onResume} (told to the mod itself, around its listeners), {@code onRelationsChanged} (the
 * relations shortcut's own notice).
 */
final class LegacyEvents {

    private final Loader loader;
    private final List<Runnable> removals = new ArrayList<>();

    LegacyEvents(Loader loader) {
        this.loader = loader;
    }

    /** Registers the listeners of the instance at index i (its owner in ModTimes). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    void adapt(int i, SteinMod m) {
        Class<?> o = Object.class;
        Class<?> f = float.class;
        Class<?> n = int.class;
        on(i, m, "beforeStartGame", GameStarting.class, e -> m.beforeStartGame());
        on(i, m, "afterStartGame", GameStarted.class, e -> m.afterStartGame());
        on(i, m, "onTickEnd", ClientTick.End.class, e -> m.onTickEnd());
        on(i, m, "onKeyInput", KeyInput.Post.class, e -> m.onKeyInput());
        on(i, m, "onMouseInput", MouseInput.Post.class, e -> m.onMouseInput());
        on(i, m, "onOverlay", HudDraw.UnderGrid.class, e -> m.onOverlay(e.partialTicks()), f);
        on(i, m, "onOverlayTop", HudDraw.Top.class, e -> m.onOverlayTop(e.partialTicks()), f);
        on(
                i,
                m,
                "beforeDrawScreen",
                ScreenDraw.Pre.class,
                e -> m.beforeDrawScreen(e.screen(), e.mouseX(), e.mouseY(), e.partialTicks()),
                o,
                n,
                n,
                f);
        on(
                i,
                m,
                "afterDrawScreen",
                ScreenDraw.Post.class,
                e -> m.afterDrawScreen(e.screen(), e.mouseX(), e.mouseY(), e.partialTicks()),
                o,
                n,
                n,
                f);
        on(
                i,
                m,
                "onGuiMouseInput",
                ScreenMouse.Pre.class,
                e -> {
                    if (m.onGuiMouseInput(e.screen())) {
                        e.cancel();
                    }
                },
                o);
        on(
                i,
                m,
                "onChat",
                ChatReceived.class,
                e -> {
                    if (e.type() == 2) {
                        return; // the older callback never saw the action bar
                    }
                    Object r = m.onChat(e.message());
                    if (r == null) {
                        e.cancel();
                    } else {
                        e.message((IChatComponent) r);
                    }
                },
                o);
        on(
                i,
                m,
                "onChatLine",
                ChatLineAdded.class,
                e -> {
                    Object r = m.onChatLine(e.message(), e.id());
                    if (r == null) {
                        e.cancel();
                    } else {
                        e.message((IChatComponent) r);
                    }
                },
                o,
                n);
        on(
                i,
                m,
                "onChatRowDrawn",
                ChatRowDraw.class,
                e -> m.onChatRowDrawn(e.message(), e.x(), e.y(), e.width(), e.alpha()),
                o,
                n,
                n,
                n,
                n);
        on(
                i,
                m,
                "onGuiKey",
                ScreenKey.Pre.class,
                e -> {
                    if (m.onGuiKey(e.screen(), e.character(), e.key())) {
                        e.cancel();
                    }
                },
                o,
                char.class,
                n);
        on(
                i,
                m,
                "onChatClick",
                ChatClick.class,
                e -> {
                    if (m.onChatClick(e.screen(), e.component())) {
                        e.cancel();
                    }
                },
                o,
                o);
        on(i, m, "onJoinGame", ServerJoined.class, e -> m.onJoinGame());
        on(
                i,
                m,
                "onGuiInit",
                ScreenInit.Post.class,
                e -> m.onGuiInit(e.screen(), (List<Object>) (List) e.buttons()),
                o,
                List.class);
        on(
                i,
                m,
                "onGuiAction",
                ScreenAction.Pre.class,
                e -> {
                    if (m.onGuiAction(e.screen(), e.button())) {
                        e.cancel();
                    }
                },
                o,
                o);
        on(
                i,
                m,
                "onFov",
                FovCompute.class,
                e -> e.fov(m.onFov(e.fov(), e.partialTicks(), e.useFovSetting())),
                f,
                f,
                boolean.class);
        on(i, m, "onFovModifier", FovFactor.class, e -> e.factor(m.onFovModifier(e.factor())), f);
        on(i, m, "onTextureStitch", AtlasStitch.class, e -> m.onTextureStitch(e.textureMap()), o);
        on(i, m, "onModelsReloaded", ResourcesReloaded.class, e -> m.onModelsReloaded());
        on(
                i,
                m,
                "onItemModel",
                ItemModelSelect.class,
                e -> {
                    Object r = m.onItemModel(e.stack(), e.model());
                    if (r instanceof IBakedModel model) {
                        e.model(model);
                    }
                },
                o,
                o);
        on(
                i,
                m,
                "onArmorTexture",
                ArmorTexture.class,
                e -> {
                    Object r = m.onArmorTexture(e.stack(), e.layer(), e.overlay(), e.texture());
                    if (r instanceof ResourceLocation loc) {
                        e.texture(loc);
                    }
                },
                o,
                n,
                String.class,
                o);
        on(
                i,
                m,
                "onBlockModel",
                BlockModelSelect.class,
                e -> {
                    Object r = m.onBlockModel(e.world(), e.state(), e.pos(), e.model());
                    if (r == GameHooks.NO_BLOCK_MODEL) {
                        e.hide();
                    } else if (r instanceof IBakedModel model) {
                        e.model(model);
                    }
                },
                o,
                o,
                o,
                o);
        on(
                i,
                m,
                "onAttackEntity",
                AttackEntity.class,
                e -> {
                    if (m.onAttackEntity(e.target())) {
                        e.cancel();
                    }
                },
                o);
        on(
                i,
                m,
                "onInteractEntity",
                InteractEntity.class,
                e -> {
                    if (m.onInteractEntity(e.target())) {
                        e.cancel();
                    }
                },
                o);
        on(
                i,
                m,
                "onWindowClick",
                WindowClick.class,
                e -> {
                    if (m.onWindowClick(e.windowId(), e.slot(), e.button(), e.mode())) {
                        e.cancel();
                    }
                },
                n,
                n,
                n,
                n);
        on(
                i,
                m,
                "onSlotChanged",
                SlotChanged.class,
                e -> m.onSlotChanged(e.windowId(), e.slot(), e.stack()),
                n,
                n,
                o);
        on(i, m, "onWindowItems", WindowItems.class, e -> m.onWindowItems(e.windowId()), n);
        on(
                i,
                m,
                "onEntityHurt",
                EntityHurt.class,
                e -> {
                    if (m.onEntityHurt(e.entity())) {
                        e.cancel();
                    }
                },
                o);
        on(i, m, "onShutdown", GameStopping.class, e -> m.onShutdown());
        on(
                i,
                m,
                "onDisconnected",
                ServerLeft.class,
                e -> {
                    if (e.reason() != null) {
                        m.onDisconnected(e.address(), e.reason()); // only the disconnect screen
                    }
                },
                String.class,
                String.class);
        on(i, m, "onEntityDeath", EntityDeath.class, e -> m.onEntityDeath(e.entity()), o);
        on(
                i,
                m,
                "onHealthChanged",
                HealthChanged.class,
                e ->
                        m.onHealthChanged(
                                e.entity(),
                                e.oldHealth(),
                                e.newHealth(),
                                e.oldAbsorption(),
                                e.newAbsorption()),
                o,
                f,
                f,
                f,
                f);
        on(
                i,
                m,
                "onHideGameHitbox",
                GameHitboxDraw.class,
                e -> {
                    if (m.onHideGameHitbox(e.entity())) {
                        e.cancel();
                    }
                },
                o);
        on(
                i,
                m,
                "onPlayerList",
                PlayerListDraw.class,
                e -> {
                    if (m.onPlayerList(e.overlay(), e.width(), e.scoreboard(), e.objective())) {
                        e.cancel();
                    }
                },
                o,
                n,
                o,
                o);
        on(
                i,
                m,
                "onPlayerListName",
                PlayerListName.class,
                e -> {
                    String r = m.onPlayerListName(e.info(), e.name());
                    if (r != null) {
                        e.name(r);
                    }
                },
                o,
                String.class);
        on(
                i,
                m,
                "onNametag",
                NameLabelText.class,
                e -> {
                    Object r = m.onNametag(e.entity(), e.name());
                    if (r instanceof IChatComponent name) {
                        e.name(name);
                    }
                },
                o,
                o);
        on(
                i,
                m,
                "onCustomPayload",
                PluginMessage.In.class,
                e -> m.onCustomPayload(e.channel(), e.data()),
                String.class,
                byte[].class);
        on(
                i,
                m,
                "onSendChat",
                ChatSend.class,
                e -> {
                    String r = m.onSendChat(e.message());
                    if (r == null) {
                        e.cancel();
                    } else {
                        e.message(r);
                    }
                },
                String.class);
        on(
                i,
                m,
                "onPlaySound",
                SoundPlay.class,
                e -> {
                    Object r = m.onPlaySound(e.sound());
                    if (r == null) {
                        e.cancel();
                    } else {
                        e.sound((ISound) r);
                    }
                },
                o);
        entityLook(i, m);
        renderWorld(i, m);
    }

    /** Takes every adapter registration back (the Loader stopping, the tests). */
    void removeAll() {
        for (Runnable r : removals) {
            r.run();
        }
        removals.clear();
    }

    private <E extends Event> void on(
            int i,
            SteinMod m,
            String method,
            Class<E> type,
            EventListener<? super E> listener,
            Class<?>... params) {
        if (!Overrides.overrides(m, method, params)) {
            return;
        }
        ModInfo owner = ModTimes.owner(i);
        removals.add(
                LoaderEventHost.BUS.register(type, listener, owner.priority(), i, owner.id)
                        ::remove);
    }

    /**
     * The older per-entity questions (hidden, ghost, tint) as a provider of the entity's look,
     * asked once per entity per frame by Stein GFX: hidden ends it, as before.
     */
    private void entityLook(int i, SteinMod m) {
        Class<?> o = Object.class;
        boolean hide = Overrides.overrides(m, "onHideEntity", o);
        boolean ghost = Overrides.overrides(m, "onGhostEntity", o);
        boolean color = Overrides.overrides(m, "onEntityColor", o, int.class);
        if (!hide && !ghost && !color) {
            return;
        }
        removals.add(
                EntityAppearance.register(
                                ModTimes.owner(i).priority(),
                                (entity, out) -> {
                                    if (!loader.active(i)
                                            || out.visibility()
                                                    == EntityAppearance.Visibility.HIDDEN) {
                                        return;
                                    }
                                    if (hide && m.onHideEntity(entity)) {
                                        out.hidden();
                                        return;
                                    }
                                    if (ghost
                                            && out.visibility()
                                                    == EntityAppearance.Visibility.VISIBLE
                                            && m.onGhostEntity(entity)) {
                                        out.ghost();
                                    }
                                    if (color) {
                                        out.tint(m.onEntityColor(entity, out.tint()));
                                    }
                                })
                        ::remove);
    }

    /**
     * The older onRenderWorld as a drawer of the layer after the translucent terrain, each mod in a
     * render session of its own, its time counted for it.
     */
    private void renderWorld(int i, SteinMod m) {
        if (!Overrides.overrides(m, "onRenderWorld", float.class)) {
            return;
        }
        removals.add(
                WorldDraw.register(
                                WorldDraw.Layer.AFTER_TRANSLUCENT,
                                ModTimes.owner(i).priority(),
                                partialTicks -> {
                                    if (!loader.active(i)) {
                                        return;
                                    }
                                    LoaderRender.INSTANCE.nextSession();
                                    if (ModProfile.active) {
                                        ModProfile.drawOwner = i;
                                    }
                                    long t = System.nanoTime();
                                    try {
                                        m.onRenderWorld(partialTicks);
                                    } finally {
                                        ModTimes.add(i, ModProfile.WORLD, System.nanoTime() - t);
                                        ModProfile.drawOwner = -1;
                                    }
                                })
                        ::remove);
    }
}
