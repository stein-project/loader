# The typed event catalog: one entry per point (or per holder with phases).
# Each field: (type, name, mutable, doc). Contract: phase, chain, caps, thread. flags: Point flags.

IMPORTS = {
    "TextureMap": "net.minecraft.client.renderer.texture.TextureMap",
    "WorldClient": "net.minecraft.client.multiplayer.WorldClient",
    "Chunk": "net.minecraft.world.chunk.Chunk",
    "Entity": "net.minecraft.entity.Entity",
    "EntityLivingBase": "net.minecraft.entity.EntityLivingBase",
    "EntityPlayerSP": "net.minecraft.client.entity.EntityPlayerSP",
    "GuiScreen": "net.minecraft.client.gui.GuiScreen",
    "GuiButton": "net.minecraft.client.gui.GuiButton",
    "ItemStack": "net.minecraft.item.ItemStack",
    "List": "java.util.List",
    "IChatComponent": "net.minecraft.util.IChatComponent",
    "GuiPlayerTabOverlay": "net.minecraft.client.gui.GuiPlayerTabOverlay",
    "Scoreboard": "net.minecraft.scoreboard.Scoreboard",
    "ScoreObjective": "net.minecraft.scoreboard.ScoreObjective",
    "NetworkPlayerInfo": "net.minecraft.client.network.NetworkPlayerInfo",
    "IBakedModel": "net.minecraft.client.resources.model.IBakedModel",
    "IBlockAccess": "net.minecraft.world.IBlockAccess",
    "IBlockState": "net.minecraft.block.state.IBlockState",
    "BlockPos": "net.minecraft.util.BlockPos",
    "EnumFacing": "net.minecraft.util.EnumFacing",
    "ResourceLocation": "net.minecraft.util.ResourceLocation",
    "EntityFX": "net.minecraft.client.particle.EntityFX",
    "ISound": "net.minecraft.client.audio.ISound",
    "Packet": "net.minecraft.network.Packet",
}

O = "OWNED"
T = "TIMED"
S = "SESSION"
D = "DRAWS"


def ev(name, phase, chain, caps=(), thread="GAME", flags=(), prof="EVENTS", fields=(), cancel=None,
       doc="", post="void", extra="", javadoc_extra=""):
    if cancel is None:
        cancel = "CANCEL" in caps
    return dict(name=name, phase=phase, chain=chain, caps=list(caps), thread=thread, flags=list(flags),
                prof=prof, fields=list(fields), cancel=cancel, doc=doc, post=post, extra=extra)


def holder(name, doc, phases, extra=""):
    return dict(holder=name, doc=doc, phases=phases, extra=extra)


SCREEN = ("GuiScreen", "screen", False, "the screen")

CATALOG = [
    # ---------------- life cycle ----------------
    ev("GameStarting", "PRE", "ALL", flags=[O],
       doc="The game is about to start (before Minecraft.startGame): the mods are loaded, nothing of the "
           "game is. The place to add resource packs and read configuration that the first resource load "
           "needs. Fires once.\n\nReplaces {@code SteinMod.beforeStartGame}."),
    ev("GameStarted", "POST", "ALL", flags=[O],
       doc="The game has started (after Minecraft.startGame): window, resources and options are ready. "
           "The place to register HUD elements, keys and listeners. Fires once.\n\nReplaces "
           "{@code SteinMod.afterStartGame}."),
    ev("GameStopping", "AT", "ALL", thread="SHUTDOWN",
       doc="The game is exiting: save what must survive. Fires once, on the Loader's shutdown thread, "
           "while the game is going away: do not touch the world, the screens or the renderer.\n\n"
           "Replaces {@code SteinMod.onShutdown}."),
    holder("ClientTick",
           "A client tick (20 per second while the game runs, in menus too). Listen to {@link Start} or "
           "{@link End}.",
           [ev("Start", "PRE", "ALL", flags=[O], prof="TICK",
               doc="Before the game's tick (Minecraft.runTick): input, the player and the world have not "
                   "moved yet."),
            ev("End", "POST", "ALL", flags=[O, T], prof="TICK",
               doc="After the game's tick: everything of this tick happened. The time spent here counts "
                   "for the mod in F3.\n\nReplaces {@code SteinMod.onTickEnd}.")]),
    ev("FrameStart", "PRE", "ALL", prof="EVENTS",
       doc="Before each frame is rendered (EntityRenderer.updateCameraAndRender), in menus and loading "
           "screens too. Runs every frame: answer quickly, without allocating."),
    ev("FrameEnd", "POST", "ALL", prof="EVENTS",
       doc="After each frame was shown (the end of Display.update, after the buffer swap), in menus and "
           "loading screens too. Runs every frame: answer quickly, without allocating."),
    ev("ResourcesReloaded", "POST", "ALL", flags=[O],
       doc="The resources were (re)loaded: models and the texture atlas are ready (after "
           "ModelManager.onResourceManagerReload). Fires at start and on every resource reload (F3+T, "
           "a resource pack change).\n\nReplaces {@code SteinMod.onModelsReloaded}."),
    ev("AtlasStitch", "PRE", "ALL", caps=["MODIFY"], flags=[O],
       fields=[("TextureMap", "textureMap", False,
                "the block and item atlas being built: register extra sprites on it")],
       doc="The block and item texture atlas is about to be built (TextureMap.loadSprites), on every "
           "resource reload: register the extra sprites a mod draws with.\n\nReplaces "
           "{@code SteinMod.onTextureStitch}."),
    ev("WorldChanged", "POST", "ALL", flags=[O],
       fields=[("WorldClient", "previous", False, "the world left, or null"),
               ("WorldClient", "world", False, "the world now, or null (back to the menus)")],
       doc="The client world changed: joining a server or a singleplayer world, a dimension change, "
           "leaving to the menus (Minecraft.loadWorld). The new world is already set and the player "
           "has not spawned in it yet. Everything kept about the old world (entities, chunks) is gone "
           "with it: no EntityRemoved or ChunkUnloaded is sent for them."),
    ev("ChunkLoaded", "POST", "ALL",
       fields=[("Chunk", "chunk", False, "the chunk, filled in")],
       doc="A whole chunk's data arrived from the server and was filled in (both chunk packets), on the "
           "game thread. Fires again when the server resends a whole chunk; an update of only some of "
           "its sections does not fire it (the block changes show in the chunk as usual)."),
    ev("ChunkUnloaded", "PRE", "ALL",
       fields=[("Chunk", "chunk", False, "the chunk, still in the world")],
       doc="A chunk is about to leave the client world (ChunkProviderClient.unloadChunk).\n\nNot sent "
           "for the chunks of a world that is left: drop what you keep per chunk on {@code "
           "WorldChanged}."),
    ev("EntityAdded", "POST", "ALL",
       fields=[("Entity", "entity", False, "the entity")],
       doc="An entity joined the client world (spawned by the server, the player on a world change). "
           "Entities already in the world when a mod starts listening are not announced again."),
    ev("EntityRemoved", "POST", "ALL",
       fields=[("Entity", "entity", False, "the entity")],
       doc="An entity left the client world (despawned, killed, out of range, its chunk unloaded)."
           "\n\nNot sent for the entities of a world that is left: drop what you keep per entity "
           "on {@code WorldChanged}."),
    # ---------------- input ----------------
    holder("KeyInput",
           "A keyboard event of the game's input loop (Minecraft.runTick), with its key. Screens get "
           "their keys through {@link ScreenKey}. Listen to {@link Pre} or {@link Post}.",
           [ev("Pre", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O], prof="INPUT",
               fields=[("int", "key", False, "the LWJGL key code (org.lwjgl.input.Keyboard.KEY_*)"),
                       ("char", "character", False, "the typed character, or 0"),
                       ("boolean", "down", False, "pressed (true) or released"),
                       ("boolean", "repeat", False, "a repeat of a held key")],
               doc="Before the game sees the key. Cancelled, the game never sees it (no key binding "
                   "reacts, no {@link Post})."),
            ev("Post", "POST", "ALL", flags=[O], prof="INPUT",
               fields=[("int", "key", False, "the LWJGL key code (org.lwjgl.input.Keyboard.KEY_*)"),
                       ("char", "character", False, "the typed character, or 0"),
                       ("boolean", "down", False, "pressed (true) or released"),
                       ("boolean", "repeat", False, "a repeat of a held key")],
               doc="After the game handled the key: key bindings already reflect it.\n\nReplaces "
                   "{@code SteinMod.onKeyInput}.")]),
    holder("MouseInput",
           "A mouse event of the game's input loop (Minecraft.runTick), with its data. Screens get their "
           "mouse through {@link ScreenMouse}. Listen to {@link Pre} or {@link Post}.",
           [ev("Pre", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O], prof="INPUT",
               fields=[("int", "button", False, "the button (0 left, 1 right, 2 middle), or -1 for a move or a wheel turn"),
                       ("boolean", "down", False, "pressed (true) or released"),
                       ("int", "wheel", False, "the wheel turn: positive up, negative down, 0 none"),
                       ("int", "x", False, "the window x in pixels"),
                       ("int", "y", False, "the window y in pixels, from the bottom")],
               doc="Before the game sees the event. Cancelled, the game never sees it (no click, no "
                   "{@link Post})."),
            ev("Post", "POST", "ALL", flags=[O], prof="INPUT",
               fields=[("int", "button", False, "the button (0 left, 1 right, 2 middle), or -1 for a move or a wheel turn"),
                       ("boolean", "down", False, "pressed (true) or released"),
                       ("int", "wheel", False, "the wheel turn: positive up, negative down, 0 none"),
                       ("int", "x", False, "the window x in pixels"),
                       ("int", "y", False, "the window y in pixels, from the bottom")],
               doc="After the game handled the event.\n\nReplaces {@code SteinMod.onMouseInput}.")]),
    ev("MouseWheel", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O], prof="INPUT",
       fields=[("int", "wheel", False, "the turn: positive up, negative down")],
       doc="The game is about to use a wheel turn while playing (the hotbar slot, the spectator's "
           "speed). Cancelled, the game sees no turn; the rest of the mouse event goes on. The Lens "
           "zoom uses it."),
    ev("MouseLook", "PRE", "CHAIN", caps=["MODIFY", "CANCEL"], prof="INPUT",
       fields=[("float", "yaw", True, "the frame's horizontal turn, in the game's units (EntityPlayerSP.setAngles)"),
               ("float", "pitch", True, "the frame's vertical turn")],
       doc="The mouse is about to turn the player's view this frame (both calls of "
           "EntityPlayerSP.setAngles in EntityRenderer.updateCameraAndRender, the smooth camera's too). "
           "Change the turn, or cancel to not turn this frame. Runs every frame: answer quickly."),
    ev("MovementInput", "POST", "CHAIN", caps=["MODIFY"], prof="TICK",
       fields=[("net.minecraft.util.MovementInput", "input", False,
                "the game's movement input: change its fields (moveForward, moveStrafe, jump, sneak)")],
       doc="The player's movement input was just read from the keys (EntityPlayerSP.onLivingUpdate), "
           "before the game moves the player with it. Changing it changes the movement: it is logic, "
           "and the server sees the result."),
    ev("HotbarSelect", "PRE", "CHAIN", caps=["MODIFY", "CANCEL"], flags=[O],
       fields=[("int", "previous", False, "the slot the server knows (0 to 8)"),
               ("int", "slot", True, "the slot selected now (0 to 8)")],
       doc="The selected hotbar slot changed (number keys, the wheel, a mod), right before the game "
           "tells the server (PlayerControllerMP.syncCurrentPlayItem, every tick and before each click). "
           "Change the slot, or cancel to go back to {@link #previous()}."),
    # ---------------- screens ----------------
    ev("ScreenOpen", "PRE", "CHAIN", caps=["REPLACE", "CANCEL"], flags=[O],
       fields=[("GuiScreen", "current", False, "the screen open now, or null (playing)"),
               ("GuiScreen", "screen", True, "the screen about to open, or null (closing the current one)")],
       doc="A screen is about to open, or the current one to close (every Minecraft.displayGuiScreen: "
           "the game's, the mods'). Hand another screen (or null) to open that instead, or cancel to keep "
           "the current one. A null screen with no world becomes the title screen, as the game does."),
    holder("ScreenInit",
           "A screen is being built (initGui, from GuiScreen.setWorldAndResolution): when it opens and "
           "whenever the window is resized. Listen to {@link Pre} or {@link Post}.",
           [ev("Pre", "PRE", "ALL", flags=[O], fields=[SCREEN],
               doc="Before initGui: the screen's size is set; its buttons are about to be rebuilt."),
            ev("Post", "POST", "ALL", caps=["MODIFY"], flags=[O],
               fields=[SCREEN, ("List<GuiButton>", "buttons", False,
                                "the screen's button list: add or remove buttons (ScreenAction gets their clicks)")],
               doc="After initGui: add buttons of your own.\n\nReplaces {@code SteinMod.onGuiInit}.")]),
    holder("ScreenDraw",
           "The open screen draws itself, every frame. Listen to {@link Pre} or {@link Post}.",
           [ev("Pre", "PRE", "FIRST_WINS", caps=["CANCEL", "DRAW"], flags=[O, T, D], prof="SCREEN",
               fields=[SCREEN, ("int", "mouseX", False, "the mouse x, in GUI pixels"),
                       ("int", "mouseY", False, "the mouse y, in GUI pixels"),
                       ("float", "partialTicks", False, "the fraction of the tick")],
               doc="Before the screen draws: draw under it, or cancel to leave the screen undrawn this "
                   "frame (draw your own instead).\n\nReplaces {@code SteinMod.beforeDrawScreen}."),
            ev("Post", "POST", "ALL", caps=["DRAW"], flags=[O, T, D], prof="SCREEN",
               fields=[SCREEN, ("int", "mouseX", False, "the mouse x, in GUI pixels"),
                       ("int", "mouseY", False, "the mouse y, in GUI pixels"),
                       ("float", "partialTicks", False, "the fraction of the tick")],
               doc="After the screen drew: draw over it.\n\nReplaces {@code SteinMod.afterDrawScreen}.")]),
    holder("ScreenKey",
           "A key typed on an open screen (GuiScreen.keyTyped). Listen to {@link Pre} or {@link Post}.",
           [ev("Pre", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O], prof="INPUT",
               fields=[SCREEN, ("char", "character", False, "the typed character, or 0"),
                       ("int", "key", False, "the LWJGL key code")],
               doc="Before the screen gets the key. Cancelled, the screen does not.\n\nReplaces "
                   "{@code SteinMod.onGuiKey}."),
            ev("Post", "POST", "ALL", flags=[O], prof="INPUT",
               fields=[SCREEN, ("char", "character", False, "the typed character, or 0"),
                       ("int", "key", False, "the LWJGL key code")],
               doc="After the screen handled the key.")]),
    holder("ScreenMouse",
           "A mouse event on an open screen (GuiScreen.handleMouseInput). Listen to {@link Pre} or "
           "{@link Post}.",
           [ev("Pre", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O], prof="INPUT",
               fields=[SCREEN, ("int", "button", False, "the button, or -1 for a move or a wheel turn"),
                       ("boolean", "down", False, "pressed (true) or released"),
                       ("int", "x", False, "the mouse x, in GUI pixels"),
                       ("int", "y", False, "the mouse y, in GUI pixels"),
                       ("int", "wheel", False, "the wheel turn, or 0")],
               doc="Before the screen gets the event. Cancelled, the screen does not.\n\nReplaces "
                   "{@code SteinMod.onGuiMouseInput}."),
            ev("Post", "POST", "ALL", flags=[O], prof="INPUT",
               fields=[SCREEN, ("int", "button", False, "the button, or -1 for a move or a wheel turn"),
                       ("boolean", "down", False, "pressed (true) or released"),
                       ("int", "x", False, "the mouse x, in GUI pixels"),
                       ("int", "y", False, "the mouse y, in GUI pixels"),
                       ("int", "wheel", False, "the wheel turn, or 0")],
               doc="After the screen handled the event.")]),
    holder("ScreenAction",
           "A button on a screen was clicked (GuiScreen.actionPerformed). Listen to {@link Pre} or "
           "{@link Post}.",
           [ev("Pre", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O],
               fields=[SCREEN, ("GuiButton", "button", False, "the button")],
               doc="Before the screen acts. Cancelled (a button the mod added, a click it handles), the "
                   "screen does not see it.\n\nReplaces {@code SteinMod.onGuiAction}."),
            ev("Post", "POST", "ALL", flags=[O],
               fields=[SCREEN, ("GuiButton", "button", False, "the button")],
               doc="After the screen acted on the click.")]),
    holder("ScreenBackground",
           "A screen's background (GuiScreen.drawWorldBackground: the dark gradient over the world, the "
           "dirt in the menus). Listen to {@link Pre} or {@link Post}.",
           [ev("Pre", "PRE", "FIRST_WINS", caps=["CANCEL", "DRAW"], flags=[O, D], prof="SCREEN",
               fields=[SCREEN], doc="Before the background. Cancelled, it is not drawn (draw your own)."),
            ev("Post", "POST", "ALL", caps=["DRAW"], flags=[O, D], prof="SCREEN",
               fields=[SCREEN], doc="After the background, before the screen's content.")]),
    ev("Tooltip", "POST", "CHAIN", caps=["MODIFY"],
       fields=[("ItemStack", "stack", False, "the item"),
               ("List<String>", "lines", False, "the lines (formatted text): add, remove or change them"),
               ("boolean", "advanced", False, "advanced tooltips (F3+H) are on")],
       doc="An item's tooltip lines were built (every ItemStack.getTooltip: a screen's tooltip, the "
           "creative search). Runs every frame while a tooltip shows: answer quickly."),
    holder("TooltipDraw",
           "A tooltip is drawn on a screen: an item's (GuiScreen.renderToolTip, with its stack) or a "
           "text one (a chat component's hover text, a tab's or button's name in a container screen). "
           "Listen to {@link Pre} or {@link Post}.",
           [ev("Pre", "PRE", "FIRST_WINS", caps=["CANCEL", "DRAW"], flags=[D], prof="SCREEN",
               fields=[("ItemStack", "stack", False, "the item, or null for a text tooltip"),
                       ("List<String>", "lines", False, "the lines about to be drawn"),
                       ("int", "x", False, "the mouse x, in GUI pixels"),
                       ("int", "y", False, "the mouse y, in GUI pixels")],
               doc="Before the tooltip. Cancelled, it is not drawn (draw your own)."),
            ev("Post", "POST", "ALL", caps=["DRAW"], flags=[D], prof="SCREEN",
               fields=[("ItemStack", "stack", False, "the item, or null for a text tooltip"),
                       ("List<String>", "lines", False, "the lines drawn"),
                       ("int", "x", False, "the mouse x, in GUI pixels"),
                       ("int", "y", False, "the mouse y, in GUI pixels")],
               doc="After the tooltip was drawn.")]),
    ev("DebugText", "POST", "CHAIN", caps=["MODIFY"],
       fields=[("DebugText.Side", "side", False, "which side of the F3 screen"),
               ("List<String>", "lines", False, "the lines: add, remove or change them")],
       doc="The lines of the F3 screen were built, every frame while it shows: {@link Side#LEFT} (the "
           "game's position and world lines) and {@link Side#RIGHT} (system lines, with the Stein lines "
           "already in).",
       extra='''
    /** A side of the F3 screen. */
    public enum Side {
        /** The left column: position, world and chunk lines. */
        LEFT,
        /** The right column: Java, memory, the graphics card, the targeted block. */
        RIGHT
    }
'''),
    ev("MainMenuBranding", "POST", "CHAIN", caps=["MODIFY"],
       fields=[("List<String>", "lines", False, "the lines, from top to bottom: add or change them")],
       doc="The version lines in the title screen's bottom-left corner (\"Minecraft 1.8.9\", the Stein "
           "lines), every frame of the title screen."),
    # ---------------- HUD ----------------
    holder("HudDraw",
           "Drawing on the HUD, every frame while playing (also under a screen, as the game draws its "
           "HUD there). Each listener draws in a render session of its own; its time counts for its mod "
           "in F3. Listen to {@link UnderGrid} or {@link Top}.",
           [ev("UnderGrid", "POST", "ALL", caps=["DRAW"], flags=[O, T, S, D], prof="HUD",
               fields=[("float", "partialTicks", False, "the fraction of the tick")],
               doc="After the game's HUD, before the Stein HUD grid's elements.\n\nReplaces "
                   "{@code SteinMod.onOverlay}."),
            ev("Top", "POST", "ALL", caps=["DRAW"], flags=[O, T, S, D], prof="HUD",
               fields=[("float", "partialTicks", False, "the fraction of the tick")],
               doc="Over everything, the grid's elements included (the depth is cleared first).\n\n"
                   "Replaces {@code SteinMod.onOverlayTop}.")]),
    holder("HudElementDraw",
           "One of the game's HUD elements is drawn, with its current box: where the Stein HUD grid "
           "placed it (moved, scaled) or, for an element the grid leaves to the game, the game's own "
           "place. Health, armor, hunger and air are drawn by one call of the game and are one element, "
           "{@link Element#STATUS}. Listen to {@link Pre} or {@link Post}.",
           [ev("Pre", "PRE", "FIRST_WINS", caps=["CANCEL", "DRAW"], flags=[O, D], prof="HUD",
               fields=[("HudElementDraw.Element", "element", False, "which element"),
                       ("int", "x", False, "the box's left, in GUI pixels"),
                       ("int", "y", False, "the box's top"),
                       ("int", "width", False, "the box's width"),
                       ("int", "height", False, "the box's height"),
                       ("float", "partialTicks", False, "the fraction of the tick")],
               doc="Before the element. Cancelled, it is not drawn this frame (draw your own in its "
                   "box)."),
            ev("Post", "POST", "ALL", caps=["DRAW"], flags=[O, D], prof="HUD",
               fields=[("HudElementDraw.Element", "element", False, "which element"),
                       ("int", "x", False, "the box's left, in GUI pixels"),
                       ("int", "y", False, "the box's top"),
                       ("int", "width", False, "the box's width"),
                       ("int", "height", False, "the box's height"),
                       ("float", "partialTicks", False, "the fraction of the tick")],
               doc="After the element: draw over it.")],
           extra='''
    /** The game's HUD elements. */
    public enum Element {
        /** The crosshair. */
        CROSSHAIR,
        /** The hotbar with its items. */
        HOTBAR,
        /** Health, armor, hunger and air (and the mount's health): one call of the game. */
        STATUS,
        /** The experience bar and level. */
        EXPERIENCE,
        /** The horse's jump bar (in place of the experience bar while riding). */
        JUMP_BAR,
        /** The held item's name above the hotbar, after switching. */
        ITEM_NAME,
        /** The boss bar. */
        BOSS,
        /** The sidebar scoreboard. */
        SCOREBOARD,
        /** The action bar text (only when the Stein HUD grid draws it). */
        ACTION_BAR,
        /** The chat. */
        CHAT,
        /** The Tab list. */
        PLAYER_LIST,
        /** The pumpkin overlay. */
        PUMPKIN,
        /** The nether portal overlay. */
        PORTAL,
        /** The F3 screen. */
        DEBUG
    }
'''),
    ev("PlayerListDraw", "PRE", "FIRST_WINS", caps=["CANCEL", "DRAW"], flags=[O, T, D], prof="HUD",
       fields=[("GuiPlayerTabOverlay", "overlay", False, "the game's Tab list"),
               ("int", "width", False, "the screen's scaled width"),
               ("Scoreboard", "scoreboard", False, "the scoreboard"),
               ("ScoreObjective", "objective", False, "the Tab list objective, or null")],
       doc="The Tab list is about to be drawn (GuiPlayerTabOverlay.renderPlayerlist). Cancel and draw "
           "your own in its place.\n\nReplaces {@code SteinMod.onPlayerList}."),
    ev("PlayerListName", "AT", "CHAIN", caps=["MODIFY"], prof="HOOKS",
       fields=[("NetworkPlayerInfo", "info", False, "the player's entry"),
               ("String", "name", True, "the name to show (formatted text)")],
       doc="A player's name in the Tab list, for every line every frame while the list shows: answer "
           "quickly, and hand back the same string when nothing changed.\n\nReplaces "
           "{@code SteinMod.onPlayerListName}."),
    # ---------------- chat ----------------
    ev("ChatReceived", "PRE", "CHAIN", caps=["MODIFY", "CANCEL"], flags=[O],
       fields=[("IChatComponent", "message", True, "the message"),
               ("int", "type", False, "the packet's type: 0 chat, 1 system, 2 action bar")],
       doc="A chat packet's message, before it reaches the chat (types 0 and 1) or the action bar (type "
           "2). Change it, or cancel to drop it.\n\nReplaces {@code SteinMod.onChat} (which saw types 0 "
           "and 1 only)."),
    ev("TitleReceived", "PRE", "CHAIN", caps=["MODIFY", "CANCEL"], flags=[O],
       fields=[("String", "title", True, "the title (formatted text), or null when the packet sets none"),
               ("String", "subtitle", True, "the subtitle, or null when the packet sets none"),
               ("int", "fadeIn", True, "fade-in ticks (-1: unchanged)"),
               ("int", "stay", True, "ticks on screen (-1: unchanged)"),
               ("int", "fadeOut", True, "fade-out ticks (-1: unchanged)")],
       doc="A title packet (S45: title, subtitle, times, reset) is about to reach the screen. Change it, "
           "or cancel to drop it."),
    ev("ChatLineAdded", "PRE", "CHAIN", caps=["MODIFY", "CANCEL"], flags=[O],
       fields=[("IChatComponent", "message", True, "the message"),
               ("int", "id", False, "the game's line id (0, or the id of a line replaced in place)")],
       doc="Any message about to enter the chat (from the server, the game or a mod), after "
           "{@link ChatReceived}. Change it, or cancel to keep it out.\n\nReplaces "
           "{@code SteinMod.onChatLine}."),
    ev("ChatRowDraw", "POST", "ALL", caps=["DRAW"], prof="HOOKS",
       fields=[("IChatComponent", "message", False, "the message the row belongs to"),
               ("int", "x", False, "where the row's text starts, in the chat's own coordinates"),
               ("int", "y", False, "the row's top"),
               ("int", "width", False, "the row's dark box width"),
               ("int", "alpha", False, "how visible the row is (0 to 255)")],
       doc="A chat row was just drawn, in the chat's own coordinates (already moved and scaled). Every "
           "row on screen, every frame: answer quickly, without allocating.\n\nReplaces "
           "{@code SteinMod.onChatRowDrawn}."),
    ev("ChatClick", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O],
       fields=[SCREEN, ("IChatComponent", "component", False, "the part of the text under the mouse")],
       doc="A click on a chat text in the chat screen, before the game runs its click event (a link, a "
           "command). Cancelled, the game does not.\n\nReplaces {@code SteinMod.onChatClick}."),
    ev("ChatSend", "PRE", "CHAIN", caps=["MODIFY", "CANCEL"], flags=[O],
       fields=[("String", "message", True, "the text (a chat line or a command)")],
       doc="What the player sends from the chat screen (a message or a command), before it goes out. "
           "Change it, or cancel to send nothing.\n\nReplaces {@code SteinMod.onSendChat}."),
    # ---------------- camera ----------------
    ev("FovCompute", "AT", "CHAIN", caps=["MODIFY"], prof="HOOKS",
       fields=[("float", "fov", True, "the field of view, in degrees"),
               ("float", "partialTicks", False, "the fraction of the tick"),
               ("boolean", "useFovSetting", False, "true for the world's, false for the hand's")],
       doc="The frame's field of view (EntityRenderer.getFOVModifier: the world's and the hand's, 2 or "
           "3 times a frame). The Lens zoom divides it here at priority {@value Events#LENS_PRIORITY}.\n\n"
           "Replaces {@code SteinMod.onFov}."),
    ev("FovFactor", "AT", "CHAIN", caps=["MODIFY"], prof="HOOKS",
       fields=[("float", "factor", True, "the factor (1 = none; speed, sprint and a drawn bow change it)")],
       doc="The player's field of view factor, every tick, before the game eases the view toward it "
           "(AbstractClientPlayer.getFovModifier).\n\nReplaces {@code SteinMod.onFovModifier}."),
    ev("CameraSetup", "PRE", "CHAIN", caps=["MODIFY"], prof="HOOKS",
       fields=[("float", "yaw", True, "the view's yaw, in degrees (starts at the view entity's)"),
               ("float", "pitch", True, "the view's pitch"),
               ("float", "roll", True, "the view's roll (starts at 0)"),
               ("float", "partialTicks", False, "the fraction of the tick")],
       doc="The camera's angles for this frame (EntityRenderer.orientCamera). Changes turn the view "
           "only: the player's own rotation, aim and movement stay. In third person the view turns "
           "around the camera, not around the player. What faces the camera follows the turned view "
           "(particles, name labels and other sprites); the roll turns the view only, so those stay "
           "upright."),
    ev("HurtCamera", "AT", "CHAIN", caps=["MODIFY", "CANCEL"], prof="HOOKS",
       fields=[("float", "angle", True, "the roll of the shake, in degrees")],
       doc="The camera's roll when the player is hurt, each frame it shakes (world and hand). Change "
           "the angle, or cancel for no shake."),
    ev("ViewBobbing", "PRE", "FIRST_WINS", caps=["CANCEL"], prof="HOOKS",
       doc="The view is about to bob with the player's steps this frame (the option is on). Cancelled, "
           "it does not (world and hand)."),
    ev("HandDraw", "PRE", "FIRST_WINS", caps=["CANCEL"], prof="HOOKS",
       fields=[("float", "partialTicks", False, "the fraction of the tick")],
       doc="The first-person hand and held item are about to be drawn. Cancelled, they are not (the "
           "overlays of fire, water and a block in the face stay). To draw with the hand, use "
           "{@code WorldDraw} at the AFTER_HAND layer."),
    # ---------------- world ----------------
    ev("ItemModelSelect", "AT", "CHAIN", caps=["REPLACE"], prof="HOOKS",
       fields=[("ItemStack", "stack", False, "the item"),
               ("IBakedModel", "model", True, "the model to draw it with")],
       doc="The model an item is drawn with (ItemModelMesher.getItemModel, every item drawn): hand back "
           "a stable model per stack (the same object every frame), or the item caches stop working. "
           "For glint, color and per-context looks prefer {@code ItemAppearance}.\n\nReplaces "
           "{@code SteinMod.onItemModel}."),
    ev("BlockModelSelect", "AT", "CHAIN", caps=["REPLACE"], thread="CHUNK_BUILD", prof="HOOKS",
       fields=[("IBlockAccess", "world", False, "the chunk's view of the world"),
               ("IBlockState", "state", False, "the block"),
               ("BlockPos", "pos", False, "where"),
               ("IBakedModel", "model", True, "the model to build it with")],
       doc="The model of a marked block ({@code Game.watchBlockModel}) as its chunk is built, on the "
           "chunk build threads, several at once: the listener must be thread-safe and fast. The chunk "
           "keeps the result until it is rebuilt. For fixed rules prefer {@code BlockModelRule}.\n\n"
           "Replaces {@code SteinMod.onBlockModel}.",
       extra='''
    /** Leaves the block out of the chunk's mesh: it is not drawn at all. */
    public void hide() {
        hidden = true;
    }

    /** Whether a listener left the block out. */
    public boolean isHidden() {
        return hidden;
    }
'''),
    ev("ArmorTexture", "AT", "CHAIN", caps=["REPLACE"], prof="HOOKS",
       fields=[("ItemStack", "stack", False, "the armor piece"),
               ("int", "layer", False, "1, or 2 for leggings"),
               ("String", "overlay", False, "null, or the layer's name (\"overlay\" for dyed leather)"),
               ("ResourceLocation", "texture", True, "the texture to draw it with")],
       doc="The texture of a worn armor piece (LayerArmorBase.getArmorResource and the Stein player "
           "pose), for every piece drawn: hand back a stable location.\n\nReplaces "
           "{@code SteinMod.onArmorTexture}."),
    ev("ParticleSpawn", "PRE", "FIRST_WINS", caps=["CANCEL"], prof="HOOKS",
       fields=[("EntityFX", "particle", False, "the particle")],
       doc="A particle is about to be added (EffectRenderer.addEffect). Cancelled, it never is. Drawing "
           "a particle is Stein GFX's: change what is added, not how it is drawn."),
    ev("SoundPlay", "PRE", "CHAIN", caps=["REPLACE", "CANCEL"], prof="HOOKS",
       fields=[("ISound", "sound", True, "the sound")],
       doc="A sound is about to play (SoundHandler.playSound). Hand another sound, or cancel to stay "
           "silent.\n\nReplaces {@code SteinMod.onPlaySound}."),
    # ---------------- entities ----------------
    ev("NameLabelText", "AT", "CHAIN", caps=["MODIFY"], prof="HOOKS",
       fields=[("Entity", "entity", False, "the entity"),
               ("IChatComponent", "name", True, "the name above its head; empty text hides the label")],
       doc="The name drawn above a living entity's head, for every entity every frame: answer quickly, "
           "and hand back the same object when nothing changed (the label's text cache depends on it). "
           "For the label's look use {@code NameLabelStyle} and {@code NameLabelDecor}.\n\nReplaces "
           "{@code SteinMod.onNametag}."),
    ev("GameHitboxDraw", "PRE", "FIRST_WINS", caps=["CANCEL"], prof="HOOKS",
       fields=[("Entity", "entity", False, "the entity")],
       doc="The game's own F3+B box of an entity is about to be drawn (only while F3+B is on). "
           "Cancelled, it is not (a mod that draws its own boxes).\n\nReplaces "
           "{@code SteinMod.onHideGameHitbox}."),
    ev("EntityHurt", "PRE", "ALL", caps=["CANCEL"], flags=[O],
       fields=[("Entity", "entity", False, "the entity")],
       doc="An entity took damage (the server's status 2), before the client's effect (the red flash, "
           "the sound). Every listener hears it, even after one cancels; cancelled, the effect does not "
           "play.\n\nReplaces {@code SteinMod.onEntityHurt}."),
    ev("EntityDeath", "PRE", "ALL", flags=[O],
       fields=[("Entity", "entity", False, "the entity")],
       doc="An entity died (the server's status 3), before the death animation.\n\nReplaces "
           "{@code SteinMod.onEntityDeath}."),
    ev("HealthChanged", "POST", "ALL", flags=[O],
       fields=[("EntityLivingBase", "entity", False, "the entity"),
               ("float", "oldHealth", False, "the health before"),
               ("float", "newHealth", False, "the health now"),
               ("float", "oldAbsorption", False, "the absorption before"),
               ("float", "newAbsorption", False, "the absorption now")],
       doc="A living entity's health or absorption changed (from the server: metadata for others, the "
           "health packet for the player), already applied.\n\nReplaces "
           "{@code SteinMod.onHealthChanged}."),
    # ---------------- network ----------------
    ev("ServerConnecting", "PRE", "ALL", flags=[O],
       fields=[("String", "address", False, "the server's address, as typed (host or host:port)")],
       doc="A connection to a server is starting (the connecting screen opened)."),
    ev("ServerJoined", "POST", "ALL", flags=[O],
       fields=[("String", "address", False, "the server's address, or \"\" for a singleplayer world")],
       doc="Joining a server or a singleplayer world completed (the join packet was handled).\n\n"
           "Replaces {@code SteinMod.onJoinGame}."),
    ev("ServerLeft", "POST", "ALL", flags=[O],
       fields=[("String", "address", False, "the server's address, or \"\""),
               ("String", "reason", False, "the disconnect screen's reason, or null when the player left")],
       doc="The connection ended: the disconnect screen opened (with the reason), or the player left to "
           "the menus. Fires once per connection.\n\nReplaces {@code SteinMod.onDisconnected} (which "
           "only saw the disconnect screen)."),
    holder("PluginMessage",
           "A plugin message (custom payload) between the server and the client. Listen to {@link In} "
           "or {@link Out}.",
           [ev("In", "POST", "ALL", flags=[O],
               fields=[("String", "channel", False, "the channel"),
                       ("byte[]", "data", False, "a copy of the payload's bytes")],
               doc="A plugin message from the server (S3F), on the game thread; the game handles it as "
                   "usual.\n\nReplaces {@code SteinMod.onCustomPayload}."),
            ev("Out", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O],
               fields=[("String", "channel", False, "the channel"),
                       ("byte[]", "data", False, "a copy of the payload's bytes")],
               doc="A plugin message the client is about to send (C17) through "
                   "NetHandlerPlayClient.addToSendQueue, on the game thread. Cancelled, it is not sent. "
                   "Messages the game hands straight to the connection (the client brand right after "
                   "joining) and the rare ones sent from the network thread go out without it.")]),
    ev("PacketIn", "PRE", "FIRST_WINS", caps=["CANCEL"], thread="NETWORK",
       fields=[("Packet<?>", "packet", False, "the packet")],
       doc="A play packet from the server, as it arrives, before the game handles it. Cancelled, the "
           "game never sees it. Fires on the <b>network thread</b>: do not touch the world, the "
           "screens or the renderer here, and answer quickly (every packet passes)."),
    ev("PacketOut", "PRE", "CHAIN", caps=["REPLACE", "CANCEL"], flags=[O],
       fields=[("Packet<?>", "packet", True, "the packet")],
       doc="A play packet the client is about to send (NetHandlerPlayClient.addToSendQueue), on the game "
           "thread. Hand another packet, or cancel to send nothing. Sending is logic: the server sees "
           "the result.\n\nNot every packet passes here: the ones the network thread sends itself "
           "(the answer to the server's keep-alive) and the ones the game hands straight to the "
           "connection (the client brand right after joining, the resource pack status) go out "
           "without it."),
    # ---------------- interaction ----------------
    ev("AttackEntity", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O],
       fields=[("Entity", "target", False, "the entity hit")],
       doc="The player's click hit an entity, before the attack goes to the server (the arm already "
           "swung). Cancelled, nothing is sent.\n\nReplaces {@code SteinMod.onAttackEntity}."),
    ev("InteractEntity", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O],
       fields=[("Entity", "target", False, "the entity")],
       doc="A right click on an entity (both interactions of the game), before the server. Cancelled, "
           "nothing is sent.\n\nReplaces {@code SteinMod.onInteractEntity}."),
    ev("InteractBlock", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O],
       fields=[("InteractBlock.Click", "click", False, "left (start breaking) or right (use the block)"),
               ("BlockPos", "pos", False, "the block"),
               ("EnumFacing", "face", False, "the face clicked")],
       doc="A click on a block, before the server. Cancelled, nothing happens (a cancelled right click "
           "does not go on to use the held item either).",
       extra='''
    /** Which click. */
    public enum Click {
        /** The left click that starts breaking the block. */
        LEFT,
        /** The right click that uses the block (or places the held one). */
        RIGHT
    }
'''),
    ev("UseItem", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O],
       fields=[("ItemStack", "stack", False, "the held item")],
       doc="The player is about to use the held item (a right click in the air, or after a block did "
           "not take the click). Cancelled, nothing is used or sent."),
    ev("WindowClick", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O],
       fields=[("int", "windowId", False, "the window (0: the player's inventory)"),
               ("int", "slot", False, "the slot number (-999: outside the window)"),
               ("int", "button", False, "the mouse button or the hotbar key"),
               ("int", "mode", False, "the click mode (0 click, 1 shift, 2 hotbar key, 3 middle, 4 drop, 5 drag, 6 double)")],
       doc="A click on an inventory slot (PlayerControllerMP.windowClick, the player's and a mod's), "
           "before the server. Cancelled, nothing happens.\n\nReplaces {@code SteinMod.onWindowClick}."),
    ev("SlotChanged", "POST", "ALL", flags=[O],
       fields=[("int", "windowId", False, "the window (-1 with slot -1: the item on the cursor)"),
               ("int", "slot", False, "the slot"),
               ("ItemStack", "stack", False, "the new item, or null")],
       doc="The server changed a slot (S2F), already applied.\n\nReplaces {@code SteinMod.onSlotChanged}."),
    ev("WindowItems", "POST", "ALL", flags=[O],
       fields=[("int", "windowId", False, "the window")],
       doc="The server sent every item of a window (S30), already applied.\n\nReplaces "
           "{@code SteinMod.onWindowItems}."),
    holder("LivingUpdate",
           "The local player's living update (EntityLivingBase.onLivingUpdate, every tick): movement, "
           "sprint, jumping. Listen to {@link Pre} or {@link Post}.",
           [ev("Pre", "PRE", "ALL", flags=[O], prof="TICK",
               fields=[("EntityPlayerSP", "player", False, "the player")],
               doc="Before the update."),
            ev("Post", "POST", "ALL", flags=[O], prof="TICK",
               fields=[("EntityPlayerSP", "player", False, "the player")],
               doc="After the update, before the player's movement is sent to the server.")]),
    ev("PlayerMove", "AT", "ALL", caps=["MODIFY"], flags=[O], prof="TICK",
       fields=[("EntityPlayerSP", "player", False, "the player")],
       doc="The local player's client-side decisions for this tick are made (EntityPlayerSP.onLivingUpdate "
           "read the movement input, applied the item-use slowdown, started or stopped sprinting and flying) "
           "and the game is about to move the player with them (the call to {@code super.onLivingUpdate}). "
           "What a listener changes on the player here (sprinting, the movement input, {@code "
           "sprintToggleTimer}) applies to this tick's movement. It is logic: the server sees the result."),
    ev("SprintChange", "POST", "CHAIN", caps=["MODIFY", "CANCEL"], flags=[O], prof="TICK",
       fields=[("EntityPlayerSP", "player", False, "the player"),
               ("boolean", "sprinting", True, "whether the player sprints now")],
       doc="The player's sprinting changed since the last tick (checked once per tick, at the end of "
           "the living update, before the server is told). Change it, or cancel to keep the previous "
           "state. It is logic: the server sees the result."),
    ev("MissPenalty", "PRE", "FIRST_WINS", caps=["CANCEL"], flags=[O],
       doc="A missed swing (aiming at nothing) is about to arm the game's click penalty: no attack for "
           "the next ten ticks. Cancelled, there is no penalty."),
    ev("HitSlowdown", "PRE", "ALL", caps=["MODIFY"], flags=[O],
       fields=[("boolean", "keepSprint", True, "keep sprinting through the hit (the game stops it)"),
               ("boolean", "keepSpeed", True, "also keep the speed the hit takes (x0.6); only with keepSprint")],
       doc="The player's hit that knocks back is about to stop the sprint and slow the player down "
           "(EntityPlayer.attackTargetEntityWithCurrentItem). It is logic: the server sees the result."),
]
