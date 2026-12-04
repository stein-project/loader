/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event.spi;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.event.DebugText;
import dev.xavier.stein.loader.api.event.Event;
import dev.xavier.stein.loader.api.event.EventListener;
import dev.xavier.stein.loader.api.event.HudElementDraw;
import dev.xavier.stein.loader.api.event.InteractBlock;
import dev.xavier.stein.loader.api.event.Subscription;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.chunk.Chunk;

import java.util.List;
import java.util.Set;

/**
 * The typed event dispatcher as the Loader drives it: installing its host, registering listeners on
 * behalf of a mod (the adapter of the older {@code SteinMod} callbacks, the Lens), suspending
 * owners, and firing each point from the game's hooks.
 *
 * <p><b>Not for mods.</b> Mods listen with {@code Events.on}. Each firing method returns at once
 * when nobody listens; otherwise it fills the point's reused event, hands it to the listeners in
 * order and returns what they left (see each event's contract).
 */
@Experimental(since = "0.2.0")
public abstract class EventBus {

    /** What {@link #screenOpen} returns when a listener cancelled: keep the current screen. */
    public static final Object KEEP_SCREEN = new Object();

    /** What {@link #blockModelSelect} returns when a listener hid the block. */
    public static final Object HIDDEN_BLOCK = new Object();

    private static volatile EventBus instance;

    /** Only the API's own dispatcher. */
    protected EventBus() {}

    /** The dispatcher. */
    public static EventBus get() {
        if (instance == null) {
            try {
                Class.forName(
                        "dev.xavier.stein.loader.api.event.Bus",
                        true,
                        EventBus.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException("the event dispatcher is missing", e);
            }
        }
        return instance;
    }

    /** Called once, by the API's dispatcher as it loads. */
    protected static void install(EventBus bus) {
        if (instance == null) {
            instance = bus;
        }
    }

    /** The Loader's side: owners, accounting, hook flags (null: none, as in the tests). */
    public abstract void host(EventHost host);

    /**
     * Registers a listener for an owner the caller names (not found from the calling class).
     *
     * @param owner the host's owner index, or -1
     * @param ownerId the owner's mod id, for the order and for suspending
     */
    public abstract <E extends Event> Subscription register(
            Class<E> type,
            EventListener<? super E> listener,
            int priority,
            int owner,
            String ownerId);

    /** The owners (mod ids) whose listeners stop firing: replaces the previous set. */
    public abstract void suspend(Set<String> ownerIds);

    /**
     * Removes every listener of an owner (a mod that failed while starting: its index goes to the
     * next mod).
     *
     * @param ownerId the owner's mod id
     */
    public abstract void removeOwner(String ownerId);

    /** Whether anyone listens to this event now. */
    public abstract boolean any(Class<? extends Event> type);

    /** The listeners of an event, in firing order, as "ownerId:priority" (suspended ones too). */
    public abstract List<String> listeners(Class<? extends Event> type);

    /** Fires {@link dev.xavier.stein.loader.api.event.GameStarting}. */
    public abstract void gameStarting();

    /** Fires {@link dev.xavier.stein.loader.api.event.GameStarted}. */
    public abstract void gameStarted();

    /** Fires {@link dev.xavier.stein.loader.api.event.GameStopping}. */
    public abstract void gameStopping();

    /** Fires {@link dev.xavier.stein.loader.api.event.ClientTick.Start}. */
    public abstract void clientTickStart();

    /** Fires {@link dev.xavier.stein.loader.api.event.ClientTick.End}. */
    public abstract void clientTickEnd();

    /** Fires {@link dev.xavier.stein.loader.api.event.FrameStart}. */
    public abstract void frameStart();

    /** Fires {@link dev.xavier.stein.loader.api.event.FrameEnd}. */
    public abstract void frameEnd();

    /** Fires {@link dev.xavier.stein.loader.api.event.ResourcesReloaded}. */
    public abstract void resourcesReloaded();

    /** Fires {@link dev.xavier.stein.loader.api.event.AtlasStitch}. */
    public abstract void atlasStitch(TextureMap textureMap);

    /** Fires {@link dev.xavier.stein.loader.api.event.WorldChanged}. */
    public abstract void worldChanged(WorldClient previous, WorldClient world);

    /** Fires {@link dev.xavier.stein.loader.api.event.ChunkLoaded}. */
    public abstract void chunkLoaded(Chunk chunk);

    /** Fires {@link dev.xavier.stein.loader.api.event.ChunkUnloaded}. */
    public abstract void chunkUnloaded(Chunk chunk);

    /** Fires {@link dev.xavier.stein.loader.api.event.EntityAdded}. */
    public abstract void entityAdded(Entity entity);

    /** Fires {@link dev.xavier.stein.loader.api.event.EntityRemoved}. */
    public abstract void entityRemoved(Entity entity);

    /** Fires {@link dev.xavier.stein.loader.api.event.KeyInput.Pre}. */
    public abstract boolean keyInputPre(int key, char character, boolean down, boolean repeat);

    /** Fires {@link dev.xavier.stein.loader.api.event.KeyInput.Post}. */
    public abstract void keyInputPost(int key, char character, boolean down, boolean repeat);

    /** Fires {@link dev.xavier.stein.loader.api.event.MouseInput.Pre}. */
    public abstract boolean mouseInputPre(int button, boolean down, int wheel, int x, int y);

    /** Fires {@link dev.xavier.stein.loader.api.event.MouseInput.Post}. */
    public abstract void mouseInputPost(int button, boolean down, int wheel, int x, int y);

    /** Fires {@link dev.xavier.stein.loader.api.event.MouseWheel}. */
    public abstract boolean mouseWheel(int wheel);

    /** Fires {@link dev.xavier.stein.loader.api.event.MouseLook}. */
    public abstract boolean mouseLook(float[] turn);

    /** Fires {@link dev.xavier.stein.loader.api.event.MovementInput}. */
    public abstract void movementInput(net.minecraft.util.MovementInput input);

    /** Fires {@link dev.xavier.stein.loader.api.event.HotbarSelect}. */
    public abstract int hotbarSelect(int previous, int slot);

    /** Fires {@link dev.xavier.stein.loader.api.event.ScreenOpen}. */
    public abstract Object screenOpen(GuiScreen current, GuiScreen screen);

    /** Fires {@link dev.xavier.stein.loader.api.event.ScreenInit.Pre}. */
    public abstract void screenInitPre(GuiScreen screen);

    /** Fires {@link dev.xavier.stein.loader.api.event.ScreenInit.Post}. */
    public abstract void screenInitPost(GuiScreen screen, List<GuiButton> buttons);

    /** Fires {@link dev.xavier.stein.loader.api.event.ScreenDraw.Pre}. */
    public abstract boolean screenDrawPre(
            GuiScreen screen, int mouseX, int mouseY, float partialTicks);

    /** Fires {@link dev.xavier.stein.loader.api.event.ScreenDraw.Post}. */
    public abstract void screenDrawPost(
            GuiScreen screen, int mouseX, int mouseY, float partialTicks);

    /** Fires {@link dev.xavier.stein.loader.api.event.ScreenKey.Pre}. */
    public abstract boolean screenKeyPre(GuiScreen screen, char character, int key);

    /** Fires {@link dev.xavier.stein.loader.api.event.ScreenKey.Post}. */
    public abstract void screenKeyPost(GuiScreen screen, char character, int key);

    /** Fires {@link dev.xavier.stein.loader.api.event.ScreenMouse.Pre}. */
    public abstract boolean screenMousePre(
            GuiScreen screen, int button, boolean down, int x, int y, int wheel);

    /** Fires {@link dev.xavier.stein.loader.api.event.ScreenMouse.Post}. */
    public abstract void screenMousePost(
            GuiScreen screen, int button, boolean down, int x, int y, int wheel);

    /** Fires {@link dev.xavier.stein.loader.api.event.ScreenAction.Pre}. */
    public abstract boolean screenActionPre(GuiScreen screen, GuiButton button);

    /** Fires {@link dev.xavier.stein.loader.api.event.ScreenAction.Post}. */
    public abstract void screenActionPost(GuiScreen screen, GuiButton button);

    /** Fires {@link dev.xavier.stein.loader.api.event.ScreenBackground.Pre}. */
    public abstract boolean screenBackgroundPre(GuiScreen screen);

    /** Fires {@link dev.xavier.stein.loader.api.event.ScreenBackground.Post}. */
    public abstract void screenBackgroundPost(GuiScreen screen);

    /** Fires {@link dev.xavier.stein.loader.api.event.Tooltip}. */
    public abstract void tooltip(ItemStack stack, List<String> lines, boolean advanced);

    /** Fires {@link dev.xavier.stein.loader.api.event.TooltipDraw.Pre}. */
    public abstract boolean tooltipDrawPre(ItemStack stack, List<String> lines, int x, int y);

    /** Fires {@link dev.xavier.stein.loader.api.event.TooltipDraw.Post}. */
    public abstract void tooltipDrawPost(ItemStack stack, List<String> lines, int x, int y);

    /** Fires {@link dev.xavier.stein.loader.api.event.DebugText}. */
    public abstract void debugText(DebugText.Side side, List<String> lines);

    /** Fires {@link dev.xavier.stein.loader.api.event.MainMenuBranding}. */
    public abstract void mainMenuBranding(List<String> lines);

    /** Fires {@link dev.xavier.stein.loader.api.event.HudDraw.UnderGrid}. */
    public abstract void hudDrawUnderGrid(float partialTicks);

    /** Fires {@link dev.xavier.stein.loader.api.event.HudDraw.Top}. */
    public abstract void hudDrawTop(float partialTicks);

    /** Fires {@link dev.xavier.stein.loader.api.event.HudElementDraw.Pre}. */
    public abstract boolean hudElementDrawPre(
            HudElementDraw.Element element,
            int x,
            int y,
            int width,
            int height,
            float partialTicks);

    /** Fires {@link dev.xavier.stein.loader.api.event.HudElementDraw.Post}. */
    public abstract void hudElementDrawPost(
            HudElementDraw.Element element,
            int x,
            int y,
            int width,
            int height,
            float partialTicks);

    /** Fires {@link dev.xavier.stein.loader.api.event.PlayerListDraw}. */
    public abstract boolean playerListDraw(
            GuiPlayerTabOverlay overlay,
            int width,
            Scoreboard scoreboard,
            ScoreObjective objective);

    /** Fires {@link dev.xavier.stein.loader.api.event.PlayerListName}. */
    public abstract String playerListName(NetworkPlayerInfo info, String name);

    /** Fires {@link dev.xavier.stein.loader.api.event.ChatReceived}. */
    public abstract IChatComponent chatReceived(IChatComponent message, int type);

    /** Fires {@link dev.xavier.stein.loader.api.event.TitleReceived}. */
    public abstract boolean titleReceived(String[] texts, int[] times);

    /** Fires {@link dev.xavier.stein.loader.api.event.ChatLineAdded}. */
    public abstract IChatComponent chatLineAdded(IChatComponent message, int id);

    /** Fires {@link dev.xavier.stein.loader.api.event.ChatRowDraw}. */
    public abstract void chatRowDraw(IChatComponent message, int x, int y, int width, int alpha);

    /** Fires {@link dev.xavier.stein.loader.api.event.ChatClick}. */
    public abstract boolean chatClick(GuiScreen screen, IChatComponent component);

    /** Fires {@link dev.xavier.stein.loader.api.event.ChatSend}. */
    public abstract String chatSend(String message);

    /** Fires {@link dev.xavier.stein.loader.api.event.FovCompute}. */
    public abstract float fovCompute(float fov, float partialTicks, boolean useFovSetting);

    /** Fires {@link dev.xavier.stein.loader.api.event.FovFactor}. */
    public abstract float fovFactor(float factor);

    /** Fires {@link dev.xavier.stein.loader.api.event.CameraSetup}. */
    public abstract void cameraSetup(float[] angles, float partialTicks);

    /** Fires {@link dev.xavier.stein.loader.api.event.HurtCamera}. */
    public abstract float hurtCamera(float angle);

    /** Fires {@link dev.xavier.stein.loader.api.event.ViewBobbing}. */
    public abstract boolean viewBobbing();

    /** Fires {@link dev.xavier.stein.loader.api.event.HandDraw}. */
    public abstract boolean handDraw(float partialTicks);

    /** Fires {@link dev.xavier.stein.loader.api.event.ItemModelSelect}. */
    public abstract IBakedModel itemModelSelect(ItemStack stack, IBakedModel model);

    /** Fires {@link dev.xavier.stein.loader.api.event.BlockModelSelect}. */
    public abstract Object blockModelSelect(
            IBlockAccess world, IBlockState state, BlockPos pos, IBakedModel model);

    /** Fires {@link dev.xavier.stein.loader.api.event.ArmorTexture}. */
    public abstract ResourceLocation armorTexture(
            ItemStack stack, int layer, String overlay, ResourceLocation texture);

    /** Fires {@link dev.xavier.stein.loader.api.event.ParticleSpawn}. */
    public abstract boolean particleSpawn(EntityFX particle);

    /** Fires {@link dev.xavier.stein.loader.api.event.SoundPlay}. */
    public abstract ISound soundPlay(ISound sound);

    /** Fires {@link dev.xavier.stein.loader.api.event.NameLabelText}. */
    public abstract IChatComponent nameLabelText(Entity entity, IChatComponent name);

    /** Fires {@link dev.xavier.stein.loader.api.event.GameHitboxDraw}. */
    public abstract boolean gameHitboxDraw(Entity entity);

    /** Fires {@link dev.xavier.stein.loader.api.event.EntityHurt}. */
    public abstract boolean entityHurt(Entity entity);

    /** Fires {@link dev.xavier.stein.loader.api.event.EntityDeath}. */
    public abstract void entityDeath(Entity entity);

    /** Fires {@link dev.xavier.stein.loader.api.event.HealthChanged}. */
    public abstract void healthChanged(
            EntityLivingBase entity,
            float oldHealth,
            float newHealth,
            float oldAbsorption,
            float newAbsorption);

    /** Fires {@link dev.xavier.stein.loader.api.event.ServerConnecting}. */
    public abstract void serverConnecting(String address);

    /** Fires {@link dev.xavier.stein.loader.api.event.ServerJoined}. */
    public abstract void serverJoined(String address);

    /** Fires {@link dev.xavier.stein.loader.api.event.ServerLeft}. */
    public abstract void serverLeft(String address, String reason);

    /** Fires {@link dev.xavier.stein.loader.api.event.PluginMessage.In}. */
    public abstract void pluginMessageIn(String channel, byte[] data);

    /** Fires {@link dev.xavier.stein.loader.api.event.PluginMessage.Out}. */
    public abstract boolean pluginMessageOut(String channel, byte[] data);

    /** Fires {@link dev.xavier.stein.loader.api.event.PacketIn}. */
    public abstract boolean packetIn(Packet<?> packet);

    /** Fires {@link dev.xavier.stein.loader.api.event.PacketOut}. */
    public abstract Packet<?> packetOut(Packet<?> packet);

    /** Fires {@link dev.xavier.stein.loader.api.event.AttackEntity}. */
    public abstract boolean attackEntity(Entity target);

    /** Fires {@link dev.xavier.stein.loader.api.event.InteractEntity}. */
    public abstract boolean interactEntity(Entity target);

    /** Fires {@link dev.xavier.stein.loader.api.event.InteractBlock}. */
    public abstract boolean interactBlock(InteractBlock.Click click, BlockPos pos, EnumFacing face);

    /** Fires {@link dev.xavier.stein.loader.api.event.UseItem}. */
    public abstract boolean useItem(ItemStack stack);

    /** Fires {@link dev.xavier.stein.loader.api.event.WindowClick}. */
    public abstract boolean windowClick(int windowId, int slot, int button, int mode);

    /** Fires {@link dev.xavier.stein.loader.api.event.SlotChanged}. */
    public abstract void slotChanged(int windowId, int slot, ItemStack stack);

    /** Fires {@link dev.xavier.stein.loader.api.event.WindowItems}. */
    public abstract void windowItems(int windowId);

    /** Fires {@link dev.xavier.stein.loader.api.event.LivingUpdate.Pre}. */
    public abstract void livingUpdatePre(EntityPlayerSP player);

    /** Fires {@link dev.xavier.stein.loader.api.event.LivingUpdate.Post}. */
    public abstract void livingUpdatePost(EntityPlayerSP player);

    /** Fires {@link dev.xavier.stein.loader.api.event.PlayerMove}. */
    public abstract void playerMove(EntityPlayerSP player);

    /** Fires {@link dev.xavier.stein.loader.api.event.SprintChange}. */
    public abstract boolean sprintChange(EntityPlayerSP player, boolean sprinting);

    /** Fires {@link dev.xavier.stein.loader.api.event.MissPenalty}. */
    public abstract boolean missPenalty();

    /** Fires {@link dev.xavier.stein.loader.api.event.HitSlowdown}. */
    public abstract int hitSlowdown();
}
