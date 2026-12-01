/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.event.spi.EventBus;
import dev.xavier.stein.loader.api.event.spi.EventHost;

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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The API's event dispatcher: the firing methods the Loader calls from the game's hooks, each one
 * filling its point's reused event and handing it to the listeners ({@link Point#post}).
 */
final class Bus extends EventBus {

    static {
        install(new Bus());
    }

    private Bus() {}

    @Override
    public void host(EventHost host) {
        Points.host(host);
    }

    @Override
    public <E extends Event> Subscription register(
            Class<E> type,
            EventListener<? super E> listener,
            int priority,
            int owner,
            String ownerId) {
        return Points.of(type).add(listener, priority, owner, ownerId);
    }

    @Override
    public void suspend(Set<String> ownerIds) {
        Points.suspend(ownerIds);
    }

    @Override
    public void removeOwner(String ownerId) {
        for (Point<?> p : Point.all()) {
            p.removeOwner(ownerId);
        }
    }

    @Override
    public boolean any(Class<? extends Event> type) {
        return Points.of(type).any();
    }

    @Override
    public List<String> listeners(Class<? extends Event> type) {
        List<String> out = new ArrayList<>();
        for (Entry e : Points.of(type).entries()) {
            out.add(e.ownerId + ":" + e.priority);
        }
        return out;
    }

    @Override
    public void gameStarting() {
        Point<GameStarting> p = GameStarting.POINT;
        if (!p.any()) {
            return;
        }
        GameStarting e = p.begin();
        try {
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void gameStarted() {
        Point<GameStarted> p = GameStarted.POINT;
        if (!p.any()) {
            return;
        }
        GameStarted e = p.begin();
        try {
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void gameStopping() {
        Point<GameStopping> p = GameStopping.POINT;
        if (!p.any()) {
            return;
        }
        GameStopping e = p.begin();
        try {
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void clientTickStart() {
        Point<ClientTick.Start> p = ClientTick.Start.POINT;
        if (!p.any()) {
            return;
        }
        ClientTick.Start e = p.begin();
        try {
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void clientTickEnd() {
        Point<ClientTick.End> p = ClientTick.End.POINT;
        if (!p.any()) {
            return;
        }
        ClientTick.End e = p.begin();
        try {
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void frameStart() {
        Point<FrameStart> p = FrameStart.POINT;
        if (!p.any()) {
            return;
        }
        FrameStart e = p.begin();
        try {
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void frameEnd() {
        Point<FrameEnd> p = FrameEnd.POINT;
        if (!p.any()) {
            return;
        }
        FrameEnd e = p.begin();
        try {
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void resourcesReloaded() {
        Point<ResourcesReloaded> p = ResourcesReloaded.POINT;
        if (!p.any()) {
            return;
        }
        ResourcesReloaded e = p.begin();
        try {
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void atlasStitch(TextureMap textureMap) {
        Point<AtlasStitch> p = AtlasStitch.POINT;
        if (!p.any()) {
            return;
        }
        AtlasStitch e = p.begin();
        try {
            e.set(textureMap);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void worldChanged(WorldClient previous, WorldClient world) {
        Point<WorldChanged> p = WorldChanged.POINT;
        if (!p.any()) {
            return;
        }
        WorldChanged e = p.begin();
        try {
            e.set(previous, world);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void chunkLoaded(Chunk chunk) {
        Point<ChunkLoaded> p = ChunkLoaded.POINT;
        if (!p.any()) {
            return;
        }
        ChunkLoaded e = p.begin();
        try {
            e.set(chunk);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void chunkUnloaded(Chunk chunk) {
        Point<ChunkUnloaded> p = ChunkUnloaded.POINT;
        if (!p.any()) {
            return;
        }
        ChunkUnloaded e = p.begin();
        try {
            e.set(chunk);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void entityAdded(Entity entity) {
        Point<EntityAdded> p = EntityAdded.POINT;
        if (!p.any()) {
            return;
        }
        EntityAdded e = p.begin();
        try {
            e.set(entity);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void entityRemoved(Entity entity) {
        Point<EntityRemoved> p = EntityRemoved.POINT;
        if (!p.any()) {
            return;
        }
        EntityRemoved e = p.begin();
        try {
            e.set(entity);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean keyInputPre(int key, char character, boolean down, boolean repeat) {
        Point<KeyInput.Pre> p = KeyInput.Pre.POINT;
        if (!p.any()) {
            return false;
        }
        KeyInput.Pre e = p.begin();
        try {
            e.set(key, character, down, repeat);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void keyInputPost(int key, char character, boolean down, boolean repeat) {
        Point<KeyInput.Post> p = KeyInput.Post.POINT;
        if (!p.any()) {
            return;
        }
        KeyInput.Post e = p.begin();
        try {
            e.set(key, character, down, repeat);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean mouseInputPre(int button, boolean down, int wheel, int x, int y) {
        Point<MouseInput.Pre> p = MouseInput.Pre.POINT;
        if (!p.any()) {
            return false;
        }
        MouseInput.Pre e = p.begin();
        try {
            e.set(button, down, wheel, x, y);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void mouseInputPost(int button, boolean down, int wheel, int x, int y) {
        Point<MouseInput.Post> p = MouseInput.Post.POINT;
        if (!p.any()) {
            return;
        }
        MouseInput.Post e = p.begin();
        try {
            e.set(button, down, wheel, x, y);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean mouseWheel(int wheel) {
        Point<MouseWheel> p = MouseWheel.POINT;
        if (!p.any()) {
            return false;
        }
        MouseWheel e = p.begin();
        try {
            e.set(wheel);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean mouseLook(float[] turn) {
        Point<MouseLook> p = MouseLook.POINT;
        if (!p.any()) {
            return false;
        }
        MouseLook e = p.begin();
        try {
            e.set(turn[0], turn[1]);
            p.post(e);
            turn[0] = e.yaw;
            turn[1] = e.pitch;
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void movementInput(net.minecraft.util.MovementInput input) {
        Point<MovementInput> p = MovementInput.POINT;
        if (!p.any()) {
            return;
        }
        MovementInput e = p.begin();
        try {
            e.set(input);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public int hotbarSelect(int previous, int slot) {
        Point<HotbarSelect> p = HotbarSelect.POINT;
        if (!p.any()) {
            return slot;
        }
        HotbarSelect e = p.begin();
        try {
            e.set(previous, slot);
            p.post(e);
            return e.cancelled ? previous : e.slot;
        } finally {
            p.end(e);
        }
    }

    @Override
    public Object screenOpen(GuiScreen current, GuiScreen screen) {
        Point<ScreenOpen> p = ScreenOpen.POINT;
        if (!p.any()) {
            return screen;
        }
        ScreenOpen e = p.begin();
        try {
            e.set(current, screen);
            p.post(e);
            return e.cancelled ? KEEP_SCREEN : e.screen;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void screenInitPre(GuiScreen screen) {
        Point<ScreenInit.Pre> p = ScreenInit.Pre.POINT;
        if (!p.any()) {
            return;
        }
        ScreenInit.Pre e = p.begin();
        try {
            e.set(screen);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void screenInitPost(GuiScreen screen, List<GuiButton> buttons) {
        Point<ScreenInit.Post> p = ScreenInit.Post.POINT;
        if (!p.any()) {
            return;
        }
        ScreenInit.Post e = p.begin();
        try {
            e.set(screen, buttons);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean screenDrawPre(GuiScreen screen, int mouseX, int mouseY, float partialTicks) {
        Point<ScreenDraw.Pre> p = ScreenDraw.Pre.POINT;
        if (!p.any()) {
            return false;
        }
        ScreenDraw.Pre e = p.begin();
        try {
            e.set(screen, mouseX, mouseY, partialTicks);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void screenDrawPost(GuiScreen screen, int mouseX, int mouseY, float partialTicks) {
        Point<ScreenDraw.Post> p = ScreenDraw.Post.POINT;
        if (!p.any()) {
            return;
        }
        ScreenDraw.Post e = p.begin();
        try {
            e.set(screen, mouseX, mouseY, partialTicks);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean screenKeyPre(GuiScreen screen, char character, int key) {
        Point<ScreenKey.Pre> p = ScreenKey.Pre.POINT;
        if (!p.any()) {
            return false;
        }
        ScreenKey.Pre e = p.begin();
        try {
            e.set(screen, character, key);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void screenKeyPost(GuiScreen screen, char character, int key) {
        Point<ScreenKey.Post> p = ScreenKey.Post.POINT;
        if (!p.any()) {
            return;
        }
        ScreenKey.Post e = p.begin();
        try {
            e.set(screen, character, key);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean screenMousePre(
            GuiScreen screen, int button, boolean down, int x, int y, int wheel) {
        Point<ScreenMouse.Pre> p = ScreenMouse.Pre.POINT;
        if (!p.any()) {
            return false;
        }
        ScreenMouse.Pre e = p.begin();
        try {
            e.set(screen, button, down, x, y, wheel);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void screenMousePost(
            GuiScreen screen, int button, boolean down, int x, int y, int wheel) {
        Point<ScreenMouse.Post> p = ScreenMouse.Post.POINT;
        if (!p.any()) {
            return;
        }
        ScreenMouse.Post e = p.begin();
        try {
            e.set(screen, button, down, x, y, wheel);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean screenActionPre(GuiScreen screen, GuiButton button) {
        Point<ScreenAction.Pre> p = ScreenAction.Pre.POINT;
        if (!p.any()) {
            return false;
        }
        ScreenAction.Pre e = p.begin();
        try {
            e.set(screen, button);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void screenActionPost(GuiScreen screen, GuiButton button) {
        Point<ScreenAction.Post> p = ScreenAction.Post.POINT;
        if (!p.any()) {
            return;
        }
        ScreenAction.Post e = p.begin();
        try {
            e.set(screen, button);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean screenBackgroundPre(GuiScreen screen) {
        Point<ScreenBackground.Pre> p = ScreenBackground.Pre.POINT;
        if (!p.any()) {
            return false;
        }
        ScreenBackground.Pre e = p.begin();
        try {
            e.set(screen);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void screenBackgroundPost(GuiScreen screen) {
        Point<ScreenBackground.Post> p = ScreenBackground.Post.POINT;
        if (!p.any()) {
            return;
        }
        ScreenBackground.Post e = p.begin();
        try {
            e.set(screen);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void tooltip(ItemStack stack, List<String> lines, boolean advanced) {
        Point<Tooltip> p = Tooltip.POINT;
        if (!p.any()) {
            return;
        }
        Tooltip e = p.begin();
        try {
            e.set(stack, lines, advanced);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean tooltipDrawPre(ItemStack stack, List<String> lines, int x, int y) {
        Point<TooltipDraw.Pre> p = TooltipDraw.Pre.POINT;
        if (!p.any()) {
            return false;
        }
        TooltipDraw.Pre e = p.begin();
        try {
            e.set(stack, lines, x, y);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void tooltipDrawPost(ItemStack stack, List<String> lines, int x, int y) {
        Point<TooltipDraw.Post> p = TooltipDraw.Post.POINT;
        if (!p.any()) {
            return;
        }
        TooltipDraw.Post e = p.begin();
        try {
            e.set(stack, lines, x, y);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void debugText(DebugText.Side side, List<String> lines) {
        Point<DebugText> p = DebugText.POINT;
        if (!p.any()) {
            return;
        }
        DebugText e = p.begin();
        try {
            e.set(side, lines);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void mainMenuBranding(List<String> lines) {
        Point<MainMenuBranding> p = MainMenuBranding.POINT;
        if (!p.any()) {
            return;
        }
        MainMenuBranding e = p.begin();
        try {
            e.set(lines);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void hudDrawUnderGrid(float partialTicks) {
        Point<HudDraw.UnderGrid> p = HudDraw.UnderGrid.POINT;
        if (!p.any()) {
            return;
        }
        HudDraw.UnderGrid e = p.begin();
        try {
            e.set(partialTicks);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void hudDrawTop(float partialTicks) {
        Point<HudDraw.Top> p = HudDraw.Top.POINT;
        if (!p.any()) {
            return;
        }
        HudDraw.Top e = p.begin();
        try {
            e.set(partialTicks);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean hudElementDrawPre(
            HudElementDraw.Element element,
            int x,
            int y,
            int width,
            int height,
            float partialTicks) {
        Point<HudElementDraw.Pre> p = HudElementDraw.Pre.POINT;
        if (!p.any()) {
            return false;
        }
        HudElementDraw.Pre e = p.begin();
        try {
            e.set(element, x, y, width, height, partialTicks);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void hudElementDrawPost(
            HudElementDraw.Element element,
            int x,
            int y,
            int width,
            int height,
            float partialTicks) {
        Point<HudElementDraw.Post> p = HudElementDraw.Post.POINT;
        if (!p.any()) {
            return;
        }
        HudElementDraw.Post e = p.begin();
        try {
            e.set(element, x, y, width, height, partialTicks);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean playerListDraw(
            GuiPlayerTabOverlay overlay,
            int width,
            Scoreboard scoreboard,
            ScoreObjective objective) {
        Point<PlayerListDraw> p = PlayerListDraw.POINT;
        if (!p.any()) {
            return false;
        }
        PlayerListDraw e = p.begin();
        try {
            e.set(overlay, width, scoreboard, objective);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public String playerListName(NetworkPlayerInfo info, String name) {
        Point<PlayerListName> p = PlayerListName.POINT;
        if (!p.any()) {
            return name;
        }
        PlayerListName e = p.begin();
        try {
            e.set(info, name);
            p.post(e);
            return e.name;
        } finally {
            p.end(e);
        }
    }

    @Override
    public IChatComponent chatReceived(IChatComponent message, int type) {
        Point<ChatReceived> p = ChatReceived.POINT;
        if (!p.any()) {
            return message;
        }
        ChatReceived e = p.begin();
        try {
            e.set(message, type);
            p.post(e);
            return e.cancelled ? null : e.message;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean titleReceived(String[] texts, int[] times) {
        Point<TitleReceived> p = TitleReceived.POINT;
        if (!p.any()) {
            return false;
        }
        TitleReceived e = p.begin();
        try {
            e.set(texts[0], texts[1], times[0], times[1], times[2]);
            p.post(e);
            texts[0] = e.title;
            texts[1] = e.subtitle;
            times[0] = e.fadeIn;
            times[1] = e.stay;
            times[2] = e.fadeOut;
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public IChatComponent chatLineAdded(IChatComponent message, int id) {
        Point<ChatLineAdded> p = ChatLineAdded.POINT;
        if (!p.any()) {
            return message;
        }
        ChatLineAdded e = p.begin();
        try {
            e.set(message, id);
            p.post(e);
            return e.cancelled ? null : e.message;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void chatRowDraw(IChatComponent message, int x, int y, int width, int alpha) {
        Point<ChatRowDraw> p = ChatRowDraw.POINT;
        if (!p.any()) {
            return;
        }
        ChatRowDraw e = p.begin();
        try {
            e.set(message, x, y, width, alpha);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean chatClick(GuiScreen screen, IChatComponent component) {
        Point<ChatClick> p = ChatClick.POINT;
        if (!p.any()) {
            return false;
        }
        ChatClick e = p.begin();
        try {
            e.set(screen, component);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public String chatSend(String message) {
        Point<ChatSend> p = ChatSend.POINT;
        if (!p.any()) {
            return message;
        }
        ChatSend e = p.begin();
        try {
            e.set(message);
            p.post(e);
            return e.cancelled ? null : e.message;
        } finally {
            p.end(e);
        }
    }

    @Override
    public float fovCompute(float fov, float partialTicks, boolean useFovSetting) {
        Point<FovCompute> p = FovCompute.POINT;
        if (!p.any()) {
            return fov;
        }
        FovCompute e = p.begin();
        try {
            e.set(fov, partialTicks, useFovSetting);
            p.post(e);
            return e.fov;
        } finally {
            p.end(e);
        }
    }

    @Override
    public float fovFactor(float factor) {
        Point<FovFactor> p = FovFactor.POINT;
        if (!p.any()) {
            return factor;
        }
        FovFactor e = p.begin();
        try {
            e.set(factor);
            p.post(e);
            return e.factor;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void cameraSetup(float[] angles, float partialTicks) {
        Point<CameraSetup> p = CameraSetup.POINT;
        if (!p.any()) {
            return;
        }
        CameraSetup e = p.begin();
        try {
            e.set(angles[0], angles[1], angles[2], partialTicks);
            p.post(e);
            angles[0] = e.yaw;
            angles[1] = e.pitch;
            angles[2] = e.roll;
        } finally {
            p.end(e);
        }
    }

    @Override
    public float hurtCamera(float angle) {
        Point<HurtCamera> p = HurtCamera.POINT;
        if (!p.any()) {
            return angle;
        }
        HurtCamera e = p.begin();
        try {
            e.set(angle);
            p.post(e);
            return e.cancelled ? 0.0F : e.angle;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean viewBobbing() {
        Point<ViewBobbing> p = ViewBobbing.POINT;
        if (!p.any()) {
            return false;
        }
        ViewBobbing e = p.begin();
        try {
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean handDraw(float partialTicks) {
        Point<HandDraw> p = HandDraw.POINT;
        if (!p.any()) {
            return false;
        }
        HandDraw e = p.begin();
        try {
            e.set(partialTicks);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public IBakedModel itemModelSelect(ItemStack stack, IBakedModel model) {
        Point<ItemModelSelect> p = ItemModelSelect.POINT;
        if (!p.any()) {
            return model;
        }
        ItemModelSelect e = p.begin();
        try {
            e.set(stack, model);
            p.post(e);
            return e.model;
        } finally {
            p.end(e);
        }
    }

    @Override
    public Object blockModelSelect(
            IBlockAccess world, IBlockState state, BlockPos pos, IBakedModel model) {
        Point<BlockModelSelect> p = BlockModelSelect.POINT;
        if (!p.any()) {
            return model;
        }
        BlockModelSelect e = p.begin();
        try {
            e.set(world, state, pos, model);
            p.post(e);
            return e.hidden ? HIDDEN_BLOCK : e.model;
        } finally {
            p.end(e);
        }
    }

    @Override
    public ResourceLocation armorTexture(
            ItemStack stack, int layer, String overlay, ResourceLocation texture) {
        Point<ArmorTexture> p = ArmorTexture.POINT;
        if (!p.any()) {
            return texture;
        }
        ArmorTexture e = p.begin();
        try {
            e.set(stack, layer, overlay, texture);
            p.post(e);
            return e.texture;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean particleSpawn(EntityFX particle) {
        Point<ParticleSpawn> p = ParticleSpawn.POINT;
        if (!p.any()) {
            return false;
        }
        ParticleSpawn e = p.begin();
        try {
            e.set(particle);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public ISound soundPlay(ISound sound) {
        Point<SoundPlay> p = SoundPlay.POINT;
        if (!p.any()) {
            return sound;
        }
        SoundPlay e = p.begin();
        try {
            e.set(sound);
            p.post(e);
            return e.cancelled ? null : e.sound;
        } finally {
            p.end(e);
        }
    }

    @Override
    public IChatComponent nameLabelText(Entity entity, IChatComponent name) {
        Point<NameLabelText> p = NameLabelText.POINT;
        if (!p.any()) {
            return name;
        }
        NameLabelText e = p.begin();
        try {
            e.set(entity, name);
            p.post(e);
            return e.name;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean gameHitboxDraw(Entity entity) {
        Point<GameHitboxDraw> p = GameHitboxDraw.POINT;
        if (!p.any()) {
            return false;
        }
        GameHitboxDraw e = p.begin();
        try {
            e.set(entity);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean entityHurt(Entity entity) {
        Point<EntityHurt> p = EntityHurt.POINT;
        if (!p.any()) {
            return false;
        }
        EntityHurt e = p.begin();
        try {
            e.set(entity);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void entityDeath(Entity entity) {
        Point<EntityDeath> p = EntityDeath.POINT;
        if (!p.any()) {
            return;
        }
        EntityDeath e = p.begin();
        try {
            e.set(entity);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void healthChanged(
            EntityLivingBase entity,
            float oldHealth,
            float newHealth,
            float oldAbsorption,
            float newAbsorption) {
        Point<HealthChanged> p = HealthChanged.POINT;
        if (!p.any()) {
            return;
        }
        HealthChanged e = p.begin();
        try {
            e.set(entity, oldHealth, newHealth, oldAbsorption, newAbsorption);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void serverConnecting(String address) {
        Point<ServerConnecting> p = ServerConnecting.POINT;
        if (!p.any()) {
            return;
        }
        ServerConnecting e = p.begin();
        try {
            e.set(address);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void serverJoined(String address) {
        Point<ServerJoined> p = ServerJoined.POINT;
        if (!p.any()) {
            return;
        }
        ServerJoined e = p.begin();
        try {
            e.set(address);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void serverLeft(String address, String reason) {
        Point<ServerLeft> p = ServerLeft.POINT;
        if (!p.any()) {
            return;
        }
        ServerLeft e = p.begin();
        try {
            e.set(address, reason);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void pluginMessageIn(String channel, byte[] data) {
        Point<PluginMessage.In> p = PluginMessage.In.POINT;
        if (!p.any()) {
            return;
        }
        PluginMessage.In e = p.begin();
        try {
            e.set(channel, data);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean pluginMessageOut(String channel, byte[] data) {
        Point<PluginMessage.Out> p = PluginMessage.Out.POINT;
        if (!p.any()) {
            return false;
        }
        PluginMessage.Out e = p.begin();
        try {
            e.set(channel, data);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean packetIn(Packet<?> packet) {
        Point<PacketIn> p = PacketIn.POINT;
        if (!p.any()) {
            return false;
        }
        PacketIn e = p.begin();
        try {
            e.set(packet);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public Packet<?> packetOut(Packet<?> packet) {
        Point<PacketOut> p = PacketOut.POINT;
        if (!p.any()) {
            return packet;
        }
        PacketOut e = p.begin();
        try {
            e.set(packet);
            p.post(e);
            return e.cancelled ? null : e.packet;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean attackEntity(Entity target) {
        Point<AttackEntity> p = AttackEntity.POINT;
        if (!p.any()) {
            return false;
        }
        AttackEntity e = p.begin();
        try {
            e.set(target);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean interactEntity(Entity target) {
        Point<InteractEntity> p = InteractEntity.POINT;
        if (!p.any()) {
            return false;
        }
        InteractEntity e = p.begin();
        try {
            e.set(target);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean interactBlock(InteractBlock.Click click, BlockPos pos, EnumFacing face) {
        Point<InteractBlock> p = InteractBlock.POINT;
        if (!p.any()) {
            return false;
        }
        InteractBlock e = p.begin();
        try {
            e.set(click, pos, face);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean useItem(ItemStack stack) {
        Point<UseItem> p = UseItem.POINT;
        if (!p.any()) {
            return false;
        }
        UseItem e = p.begin();
        try {
            e.set(stack);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean windowClick(int windowId, int slot, int button, int mode) {
        Point<WindowClick> p = WindowClick.POINT;
        if (!p.any()) {
            return false;
        }
        WindowClick e = p.begin();
        try {
            e.set(windowId, slot, button, mode);
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public void slotChanged(int windowId, int slot, ItemStack stack) {
        Point<SlotChanged> p = SlotChanged.POINT;
        if (!p.any()) {
            return;
        }
        SlotChanged e = p.begin();
        try {
            e.set(windowId, slot, stack);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void windowItems(int windowId) {
        Point<WindowItems> p = WindowItems.POINT;
        if (!p.any()) {
            return;
        }
        WindowItems e = p.begin();
        try {
            e.set(windowId);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void livingUpdatePre(EntityPlayerSP player) {
        Point<LivingUpdate.Pre> p = LivingUpdate.Pre.POINT;
        if (!p.any()) {
            return;
        }
        LivingUpdate.Pre e = p.begin();
        try {
            e.set(player);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void livingUpdatePost(EntityPlayerSP player) {
        Point<LivingUpdate.Post> p = LivingUpdate.Post.POINT;
        if (!p.any()) {
            return;
        }
        LivingUpdate.Post e = p.begin();
        try {
            e.set(player);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public void playerMove(EntityPlayerSP player) {
        Point<PlayerMove> p = PlayerMove.POINT;
        if (!p.any()) {
            return;
        }
        PlayerMove e = p.begin();
        try {
            e.set(player);
            p.post(e);
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean sprintChange(EntityPlayerSP player, boolean sprinting) {
        Point<SprintChange> p = SprintChange.POINT;
        if (!p.any()) {
            return sprinting;
        }
        SprintChange e = p.begin();
        try {
            e.set(player, sprinting);
            p.post(e);
            return e.cancelled ? !sprinting : e.sprinting;
        } finally {
            p.end(e);
        }
    }

    @Override
    public boolean missPenalty() {
        Point<MissPenalty> p = MissPenalty.POINT;
        if (!p.any()) {
            return false;
        }
        MissPenalty e = p.begin();
        try {
            p.post(e);
            return e.cancelled;
        } finally {
            p.end(e);
        }
    }

    @Override
    public int hitSlowdown() {
        Point<HitSlowdown> p = HitSlowdown.POINT;
        if (!p.any()) {
            return 0;
        }
        HitSlowdown e = p.begin();
        try {
            e.set(false, false);
            p.post(e);
            return (e.keepSprint ? 1 : 0) | (e.keepSprint && e.keepSpeed ? 2 : 0);
        } finally {
            p.end(e);
        }
    }
}
