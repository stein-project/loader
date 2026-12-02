/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import dev.xavier.stein.bridge.hooks.CameraAngles;
import dev.xavier.stein.bridge.hooks.EntityLook;
import dev.xavier.stein.bridge.hooks.FrameLook;
import dev.xavier.stein.bridge.hooks.GameHooks;
import dev.xavier.stein.bridge.hooks.HookDispatcher;
import dev.xavier.stein.bridge.hooks.HookSink;
import dev.xavier.stein.bridge.hooks.ItemLook;
import dev.xavier.stein.bridge.hooks.LookTurn;
import dev.xavier.stein.bridge.hooks.TitleText;
import dev.xavier.stein.gfx.SteinEntityDeferred;
import dev.xavier.stein.loader.api.event.DebugText;
import dev.xavier.stein.loader.api.event.HudDraw;
import dev.xavier.stein.loader.api.event.HudElementDraw;
import dev.xavier.stein.loader.api.event.InteractBlock;
import dev.xavier.stein.loader.api.event.ScreenMouse;
import dev.xavier.stein.loader.api.event.SprintChange;
import dev.xavier.stein.loader.api.event.spi.EventBus;
import dev.xavier.stein.loader.draw.LoaderDraw;
import dev.xavier.stein.loader.gui.Discord;
import dev.xavier.stein.loader.gui.News;
import dev.xavier.stein.loader.gui.Tab;
import dev.xavier.stein.loader.hud.HudGrid;
import dev.xavier.stein.loader.render.LoaderRender;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.chunk.Chunk;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * The game's hooks as the Loader receives them, each fired as its typed event (the API's
 * dispatcher, {@link EventBus}): the input, HUD, screen, chat, camera, resource, world and player
 * action points. {@link Loader} adds what keeps state of its own (start, ticks, connection).
 */
abstract class LoaderHooks implements HookDispatcher {

    /** The typed events' dispatcher (the API's); the hooks fire through it. */
    static final EventBus BUS = LoaderEventHost.BUS;

    /** The HUD elements by the Bridge's part number (HudParts: the same order). */
    private static final HudElementDraw.Element[] ELEMENTS = HudElementDraw.Element.values();

    /** Mods from the folder that the Loader accepted (F3). */
    public abstract int loadedCount();

    /** Mods running in this execution (F3). */
    public abstract int activeCount();

    /** An error of the Loader's own, to the log (the first few). */
    abstract void failLoader(String where, Throwable e);

    // ---- input ----

    @Override
    public boolean keyInputPre() {
        return BUS.keyInputPre(
                Keyboard.getEventKey(),
                Keyboard.getEventCharacter(),
                Keyboard.getEventKeyState(),
                Keyboard.isRepeatEvent());
    }

    @Override
    public void keyInput() {
        BUS.keyInputPost(
                Keyboard.getEventKey(),
                Keyboard.getEventCharacter(),
                Keyboard.getEventKeyState(),
                Keyboard.isRepeatEvent());
    }

    @Override
    public boolean mouseInputPre() {
        return BUS.mouseInputPre(
                Mouse.getEventButton(),
                Mouse.getEventButtonState(),
                Mouse.getEventDWheel(),
                Mouse.getEventX(),
                Mouse.getEventY());
    }

    @Override
    public void mouseInput() {
        BUS.mouseInputPost(
                Mouse.getEventButton(),
                Mouse.getEventButtonState(),
                Mouse.getEventDWheel(),
                Mouse.getEventX(),
                Mouse.getEventY());
    }

    @Override
    public boolean mouseWheel(int wheel) {
        return BUS.mouseWheel(wheel);
    }

    /** The frame's turn handed to MouseLook (game thread). */
    private final float[] turn = new float[2];

    @Override
    public void mouseLook(LookTurn t) {
        turn[0] = t.yaw;
        turn[1] = t.pitch;
        t.cancelled = BUS.mouseLook(turn);
        t.yaw = turn[0];
        t.pitch = turn[1];
    }

    @Override
    public void movementInput(Object input) {
        BUS.movementInput((net.minecraft.util.MovementInput) input);
    }

    @Override
    public int hotbarSelect(int previous, int slot) {
        return BUS.hotbarSelect(previous, slot);
    }

    // ---- HUD ----

    @Override
    public void overlay(float partialTicks) {
        ModTimes.frame();
        BUS.hudDrawUnderGrid(partialTicks);
        // The HUD grid: the mods' elements and the game's HUD parts that the Loader takes over.
        HudGrid.render(partialTicks);
        ModProfile.drawOwner = -1;
        // And, last, what goes over even the grid's elements (the Tab list), truly on top. The
        // grid's items (hotbar, armor, inventory) are drawn with depth, and whatever came after
        // them failed the depth test right where they are: the icons showed through the Tab list.
        // The depth is cleared here, as the game does before drawing a screen.
        if (BUS.any(HudDraw.Top.class)) {
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
            BUS.hudDrawTop(partialTicks);
        }
    }

    @Override
    public boolean hudElement(
            int part, boolean post, int x, int y, int width, int height, float partialTicks) {
        if (part < 0 || part >= ELEMENTS.length) {
            return false;
        }
        HudElementDraw.Element e = ELEMENTS[part]; // same order as the Bridge's HudParts
        if (post) {
            BUS.hudElementDrawPost(e, x, y, width, height, partialTicks);
            return false;
        }
        return BUS.hudElementDrawPre(e, x, y, width, height, partialTicks);
    }

    @Override
    public boolean playerList(Object overlay, int width, Object scoreboard, Object objective) {
        return BUS.playerListDraw(
                (GuiPlayerTabOverlay) overlay,
                width,
                (Scoreboard) scoreboard,
                (ScoreObjective) objective);
    }

    @Override
    public String playerListName(Object playerInfo, String name) {
        return BUS.playerListName((NetworkPlayerInfo) playerInfo, name);
    }

    @Override
    public void debugInfoLeft(List<String> lines) {
        BUS.debugText(DebugText.Side.LEFT, lines);
    }

    @Override
    public void debugInfoRight(List<String> lines) {
        lines.add("Stein Loader v" + Loader.VERSION);
        lines.add(I18n.format("steinloader.mods.count", loadedCount(), activeCount()));
        String times = ModTimes.summary();
        if (!times.isEmpty()) {
            lines.add(I18n.format("steinloader.mods.time", times));
        }
        BUS.debugText(DebugText.Side.RIGHT, lines);
    }

    @Override
    public void mainMenuBranding(List<String> lines) {
        lines.add("Stein Loader v" + Loader.VERSION);
        BUS.mainMenuBranding(lines);
    }

    // ---- screens ----

    @Override
    public Object screenOpen(Object current, Object screen) {
        Object r = BUS.screenOpen((GuiScreen) current, (GuiScreen) screen);
        return r == EventBus.KEEP_SCREEN ? HookSink.KEEP_SCREEN : r;
    }

    @Override
    public void screenInitPre(Object screen) {
        BUS.screenInitPre((GuiScreen) screen);
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void guiInit(Object screen, List<Object> buttons) {
        GameOps.guiInit((Loader) this, screen);
        BUS.screenInitPost((GuiScreen) screen, (List<GuiButton>) (List) buttons);
    }

    @Override
    public boolean screenDrawPre(Object screen, int mouseX, int mouseY, float partialTicks) {
        return BUS.screenDrawPre((GuiScreen) screen, mouseX, mouseY, partialTicks);
    }

    @Override
    public void afterDrawScreen(Object screen, int mouseX, int mouseY, float partialTicks) {
        BUS.screenDrawPost((GuiScreen) screen, mouseX, mouseY, partialTicks);
        // The tab, the invite and the mark over everything.
        try {
            Tab.afterDrawScreen((Loader) this, screen, mouseX, mouseY);
            Discord.afterDrawScreen(screen, mouseX, mouseY);
            News.afterDrawScreen(screen, mouseX, mouseY);
        } catch (Throwable e) {
            failLoader("menu tab", e);
        }
    }

    @Override
    public boolean guiMouseInput(Object screen) {
        try {
            if (Tab.mouseInput((Loader) this, screen)
                    || News.mouseInput(screen)
                    || Discord.mouseInput(screen)) {
                return true;
            }
        } catch (Throwable e) {
            failLoader("menu tab", e);
        }
        if (!BUS.any(ScreenMouse.Pre.class)) {
            return false;
        }
        GuiScreen s = (GuiScreen) screen;
        return BUS.screenMousePre(
                s,
                Mouse.getEventButton(),
                Mouse.getEventButtonState(),
                screenX(s),
                screenY(s),
                Mouse.getEventDWheel());
    }

    @Override
    public void guiMouseInputPost(Object screen) {
        if (BUS.any(ScreenMouse.Post.class)) {
            GuiScreen s = (GuiScreen) screen;
            BUS.screenMousePost(
                    s,
                    Mouse.getEventButton(),
                    Mouse.getEventButtonState(),
                    screenX(s),
                    screenY(s),
                    Mouse.getEventDWheel());
        }
    }

    /** The mouse event's position in the screen's GUI pixels. */
    private static int screenX(GuiScreen s) {
        return Mouse.getEventX() * s.width / Math.max(1, Minecraft.getMinecraft().displayWidth);
    }

    private static int screenY(GuiScreen s) {
        int h = Math.max(1, Minecraft.getMinecraft().displayHeight);
        return s.height - Mouse.getEventY() * s.height / h - 1;
    }

    @Override
    public boolean guiKey(Object screen, char c, int key) {
        return BUS.screenKeyPre((GuiScreen) screen, c, key);
    }

    @Override
    public void guiKeyPost(Object screen, char c, int key) {
        BUS.screenKeyPost((GuiScreen) screen, c, key);
    }

    @Override
    public boolean guiAction(Object screen, Object button) {
        return BUS.screenActionPre((GuiScreen) screen, (GuiButton) button);
    }

    @Override
    public void guiActionPost(Object screen, Object button) {
        BUS.screenActionPost((GuiScreen) screen, (GuiButton) button);
    }

    @Override
    public boolean screenBackground(Object screen, boolean post) {
        if (post) {
            BUS.screenBackgroundPost((GuiScreen) screen);
            return false;
        }
        return BUS.screenBackgroundPre((GuiScreen) screen);
    }

    @Override
    public void tooltip(Object stack, List<String> lines, boolean advanced) {
        BUS.tooltip((ItemStack) stack, lines, advanced);
    }

    @Override
    public boolean tooltipDraw(Object stack, List<String> lines, int x, int y, boolean post) {
        if (post) {
            BUS.tooltipDrawPost((ItemStack) stack, lines, x, y);
            return false;
        }
        return BUS.tooltipDrawPre((ItemStack) stack, lines, x, y);
    }

    // ---- chat ----

    @Override
    public Object chatReceived(Object message, int type) {
        return BUS.chatReceived((IChatComponent) message, type);
    }

    /** A title's texts and times handed to TitleReceived (game thread). */
    private final String[] titleTexts = new String[2];

    private final int[] titleTimes = new int[3];

    @Override
    public boolean titleReceived(TitleText t) {
        titleTexts[0] = t.title;
        titleTexts[1] = t.subtitle;
        titleTimes[0] = t.fadeIn;
        titleTimes[1] = t.stay;
        titleTimes[2] = t.fadeOut;
        boolean cancel = BUS.titleReceived(titleTexts, titleTimes);
        t.title = titleTexts[0];
        t.subtitle = titleTexts[1];
        t.fadeIn = titleTimes[0];
        t.stay = titleTimes[1];
        t.fadeOut = titleTimes[2];
        return cancel;
    }

    @Override
    public Object chatLine(Object message, int id) {
        return BUS.chatLineAdded((IChatComponent) message, id);
    }

    @Override
    public void chatRowDrawn(Object message, int x, int y, int width, int alpha) {
        BUS.chatRowDraw((IChatComponent) message, x, y, width, alpha);
    }

    @Override
    public boolean chatClick(Object screen, Object component) {
        return BUS.chatClick((GuiScreen) screen, (IChatComponent) component);
    }

    @Override
    public String sendChat(String message) {
        return BUS.chatSend(message);
    }

    // ---- camera ----

    @Override
    public float fov(float fov, float partialTicks, boolean useFovSetting) {
        return BUS.fovCompute(fov, partialTicks, useFovSetting);
    }

    @Override
    public float fovModifier(float modifier) {
        return BUS.fovFactor(modifier);
    }

    /** The angles handed to CameraSetup (game thread). */
    private final float[] angles = new float[3];

    @Override
    public void cameraSetup(CameraAngles a) {
        angles[0] = a.yaw;
        angles[1] = a.pitch;
        angles[2] = a.roll;
        BUS.cameraSetup(angles, a.partialTicks);
        a.yaw = angles[0];
        a.pitch = angles[1];
        a.roll = angles[2];
    }

    @Override
    public float hurtCamera(float angle) {
        return BUS.hurtCamera(angle);
    }

    @Override
    public boolean viewBobbing() {
        return BUS.viewBobbing();
    }

    @Override
    public boolean handDraw(float partialTicks) {
        return BUS.handDraw(partialTicks);
    }

    // ---- resources and models ----

    @Override
    public void textureStitch(Object textureMap) {
        BUS.atlasStitch((TextureMap) textureMap);
    }

    @Override
    public void modelsReloaded() {
        TerrainOps.reset(); // the block colors come from the new textures
        BUS.resourcesReloaded();
    }

    @Override
    public Object itemModel(Object stack, Object model) {
        return BUS.itemModelSelect((ItemStack) stack, (IBakedModel) model);
    }

    /** On the chunk build threads, only for marked blocks (Game.watchBlockModel). */
    @Override
    public Object blockModel(Object world, Object state, Object pos, Object model) {
        // the declarative rules first (BlockModelRule): data only, safe on these threads
        Object ruled = LoaderDraw.blockModel(state);
        if (ruled != null) {
            return ruled;
        }
        Object r =
                BUS.blockModelSelect(
                        (IBlockAccess) world,
                        (IBlockState) state,
                        (BlockPos) pos,
                        (IBakedModel) model);
        return r == EventBus.HIDDEN_BLOCK ? GameHooks.NO_BLOCK_MODEL : r;
    }

    @Override
    public Object armorTexture(Object stack, int layer, String overlay, Object location) {
        return BUS.armorTexture((ItemStack) stack, layer, overlay, (ResourceLocation) location);
    }

    @Override
    public boolean particleSpawn(Object particle) {
        return BUS.particleSpawn((EntityFX) particle);
    }

    @Override
    public Object playSound(Object sound) {
        return BUS.soundPlay((ISound) sound);
    }

    // ---- world and entities ----

    @Override
    public void chunkLoaded(Object chunk) {
        BUS.chunkLoaded((Chunk) chunk);
    }

    @Override
    public void chunkUnloaded(Object chunk) {
        BUS.chunkUnloaded((Chunk) chunk);
    }

    @Override
    public void entityAdded(Object entity) {
        BUS.entityAdded((Entity) entity);
    }

    @Override
    public void entityRemoved(Object entity) {
        BUS.entityRemoved((Entity) entity);
    }

    @Override
    public boolean entityHurt(Object entity) {
        return BUS.entityHurt((Entity) entity);
    }

    @Override
    public void entityDeath(Object entity) {
        BUS.entityDeath((Entity) entity);
    }

    @Override
    public void healthChanged(
            Object entity,
            float oldHealth,
            float newHealth,
            float oldAbsorption,
            float newAbsorption) {
        BUS.healthChanged(
                (EntityLivingBase) entity, oldHealth, newHealth, oldAbsorption, newAbsorption);
    }

    /** The frame's look of an entity: the drawing descriptions. */
    @Override
    public void entityLook(Object entity, EntityLook out) {
        LoaderDraw.entityLook(entity, out);
    }

    @Override
    public void itemLook(Object stack, ItemLook out) {
        LoaderDraw.itemLook(stack, out);
    }

    @Override
    public void frameLook(FrameLook out) {
        LoaderDraw.frameLook(out);
    }

    /**
     * A world layer: one Stein GFX recording for everything drawn there (the descriptions'
     * drawers), opened only when there is something to draw.
     */
    @Override
    public void worldLayer(int layer, float partialTicks) {
        if (!LoaderDraw.hasWork(layer)) {
            return;
        }
        LoaderRender r = LoaderRender.INSTANCE;
        r.world(true, partialTicks);
        // Under Stein GFX, everything drawn at this layer is recorded in one strict-order session
        // (one pass, with the text cache) instead of one pass per draw.
        SteinEntityDeferred.worldBegin();
        try {
            r.nextSession();
            LoaderDraw.drawLayer(layer, partialTicks);
            r.nextSession();
        } finally {
            SteinEntityDeferred.worldEnd();
            r.world(false, partialTicks);
        }
    }

    @Override
    public boolean hideGameHitbox(Object entity) {
        return BUS.gameHitboxDraw((Entity) entity);
    }

    @Override
    public Object nametag(Object entity, Object name) {
        return BUS.nameLabelText((Entity) entity, (IChatComponent) name);
    }

    // ---- player actions ----

    @Override
    public boolean attackEntity(Object target) {
        return BUS.attackEntity((Entity) target);
    }

    @Override
    public boolean interactEntity(Object target) {
        return BUS.interactEntity((Entity) target);
    }

    @Override
    public boolean interactBlock(boolean right, Object pos, Object face) {
        return BUS.interactBlock(
                right ? InteractBlock.Click.RIGHT : InteractBlock.Click.LEFT,
                (BlockPos) pos,
                (EnumFacing) face);
    }

    @Override
    public boolean useItem(Object stack) {
        return BUS.useItem((ItemStack) stack);
    }

    @Override
    public boolean windowClick(int windowId, int slot, int button, int mode) {
        return BUS.windowClick(windowId, slot, button, mode);
    }

    @Override
    public void slotChanged(int windowId, int slot, Object stack) {
        BUS.slotChanged(windowId, slot, (ItemStack) stack);
    }

    @Override
    public void windowItems(int windowId) {
        BUS.windowItems(windowId);
    }

    /** The player's sprinting at the end of the last living update (SprintChange). */
    private boolean sprintWas;

    /** The player (entity id) and its tick (ticksExisted) of that living update. */
    private int sprintEntity = -1;

    private int sprintTick = Integer.MIN_VALUE;

    @Override
    public void livingUpdate(Object player, boolean post) {
        EntityPlayerSP p = (EntityPlayerSP) player;
        if (!post) {
            // The last update seen is not this player's previous tick (the hook just turned on, a
            // new player after a world change or a respawn): the state now is the starting point,
            // not a change.
            if (p.getEntityId() != sprintEntity || p.ticksExisted != sprintTick + 1) {
                sprintWas = p.isSprinting();
            }
            BUS.livingUpdatePre(p);
            return;
        }
        BUS.livingUpdatePost(p);
        boolean now = p.isSprinting();
        if (now != sprintWas && BUS.any(SprintChange.class)) {
            boolean keep = BUS.sprintChange(p, now);
            if (keep != now) {
                p.setSprinting(keep);
                now = keep;
            }
        }
        sprintWas = now;
        sprintEntity = p.getEntityId();
        sprintTick = p.ticksExisted;
    }

    @Override
    public boolean missPenalty() {
        return BUS.missPenalty();
    }

    @Override
    public void playerMove(Object player) {
        BUS.playerMove((EntityPlayerSP) player);
    }

    @Override
    public int hitSlowdown() {
        return BUS.hitSlowdown();
    }
}
