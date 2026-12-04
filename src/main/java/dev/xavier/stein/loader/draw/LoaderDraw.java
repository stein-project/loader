/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.draw;

import dev.xavier.stein.bridge.hooks.EntityLook;
import dev.xavier.stein.bridge.hooks.EntityLooks;
import dev.xavier.stein.bridge.hooks.FrameLook;
import dev.xavier.stein.bridge.hooks.ItemLook;
import dev.xavier.stein.bridge.hooks.ItemLooks;
import dev.xavier.stein.bridge.hooks.WorldLayers;
import dev.xavier.stein.loader.ModProfile;
import dev.xavier.stein.loader.Owners;
import dev.xavier.stein.loader.api.Profiler;
import dev.xavier.stein.loader.api.draw.BlockHighlight;
import dev.xavier.stein.loader.api.draw.BlockModelRule;
import dev.xavier.stein.loader.api.draw.EntityAppearance;
import dev.xavier.stein.loader.api.draw.FogParams;
import dev.xavier.stein.loader.api.draw.ItemAppearance;
import dev.xavier.stein.loader.api.draw.NameLabelDecor;
import dev.xavier.stein.loader.api.draw.Registration;
import dev.xavier.stein.loader.api.draw.SkyColor;
import dev.xavier.stein.loader.api.draw.WorldDraw;
import dev.xavier.stein.loader.api.draw.spi.DrawHost;
import dev.xavier.stein.loader.render.LoaderRender;

import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;

/**
 * The Loader's side of the drawing descriptions (the API's {@code draw} package): it keeps the
 * providers in priority order, tells the Bridge what to ask for (and nothing when nobody
 * registered), and answers the Bridge's once-per-frame questions by running the providers on one
 * reused API object and copying the result into the Bridge's look.
 *
 * <p>Every registration belongs to the mod that made it ({@link #owner}): a turned-off mod's
 * providers leave the arrays the frame walks ({@link #suspend}), and the time of each provider
 * counts for its mod — world drawers in F3 and the profiler's world column, the once-per-frame
 * values (fog, sky, highlight) in F3 and the hooks column, the per-entity and per-item providers in
 * the profiler only (measuring them always would weigh on every entity).
 *
 * <p>State is static: the API reaches this class through ServiceLoader ({@link DrawHost#INSTANCE})
 * and the Loader's hook sink calls the static methods; both see the same registrations.
 */
public final class LoaderDraw implements DrawHost {

    private static final String DRAW_API = "dev.xavier.stein.loader.api.draw.";
    private static final int HOOKS = Profiler.Phase.HOOKS.ordinal();
    private static final int WORLD_PHASE = Profiler.Phase.WORLD.ordinal();
    private static final StackWalker WALKER =
            StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    private static final WorldDraw.Layer[] LAYERS = WorldDraw.Layer.values();
    private static final ItemAppearance.Context[] CONTEXTS = ItemAppearance.Context.values();
    private static final ItemAppearance.Glint[] GLINTS = ItemAppearance.Glint.values();

    private static final Providers ENTITY = new Providers("EntityAppearance", LoaderDraw::changed);
    private static final Providers LABEL = new Providers("NameLabelDecor", LoaderDraw::changed);
    private static final Providers ITEM = new Providers("ItemAppearance", LoaderDraw::changed);
    private static final Providers FOG = new Providers("FogParams", LoaderDraw::changed);
    private static final Providers SKY = new Providers("SkyColor", LoaderDraw::changed);
    private static final Providers HIGHLIGHT = new Providers("BlockHighlight", LoaderDraw::changed);
    private static final Providers[] WORLD = new Providers[LAYERS.length];

    static {
        for (int i = 0; i < WORLD.length; i++) {
            WORLD[i] = new Providers("WorldDraw." + LAYERS[i], LoaderDraw::changed);
        }
    }

    // The API objects handed to the providers, reused (game thread only).
    private static final EntityAppearance APPEARANCE = new EntityAppearance();
    private static final NameLabelDecor DECOR = new NameLabelDecor();
    private static final ItemAppearance ITEM_OUT = new ItemAppearance();
    private static final FogParams FOG_OUT = new FogParams();
    private static final SkyColor SKY_OUT = new SkyColor();
    private static final BlockHighlight HIGHLIGHT_OUT = new BlockHighlight();

    /** An entity of this frame has an outline: the AFTER_ENTITIES layer draws them. */
    private static boolean outlines;

    /** For ServiceLoader. */
    public LoaderDraw() {}

    // ---- owners ----

    /**
     * The owner of a registration made now: the first class on the stack outside the API's draw
     * package and this one (the mod's), as {@link Owners#ownerOf} sees it.
     */
    private static int owner() {
        Class<?> caller =
                WALKER.walk(
                        s ->
                                s.map(StackWalker.StackFrame::getDeclaringClass)
                                        .filter(
                                                c ->
                                                        c != LoaderDraw.class
                                                                && c != BlockRules.class
                                                                && !c.getName()
                                                                        .startsWith(DRAW_API))
                                        .findFirst()
                                        .orElse(null));
        return Owners.ownerOf(caller);
    }

    private static Providers[] all() {
        Providers[] out = new Providers[6 + WORLD.length];
        out[0] = ENTITY;
        out[1] = LABEL;
        out[2] = ITEM;
        out[3] = FOG;
        out[4] = SKY;
        out[5] = HIGHLIGHT;
        System.arraycopy(WORLD, 0, out, 6, WORLD.length);
        return out;
    }

    /**
     * The mods turned off now changed ({@link Owners#off}): their providers, drawers and block
     * rules leave (or return to) what the frame walks.
     */
    public static void suspend() {
        for (Providers p : all()) {
            p.refresh();
        }
        BlockRules.refresh();
    }

    /** How many times the block rules rebuilt the loaded chunks (it only grows). */
    public static int chunkRebuilds() {
        return BlockRules.rebuilds;
    }

    /** Removes everything a mod registered (it failed while starting). */
    public static void removeOwner(String id) {
        for (Providers p : all()) {
            p.removeOwner(id);
        }
        BlockRules.removeOwner(id);
    }

    /** The owners of a description's registrations ("ownerId:priority"), for the tests. */
    public static String[] owners(String description) {
        for (Providers p : all()) {
            if (p.what.equals(description)) {
                return p.owners();
            }
        }
        return new String[0];
    }

    // ---- DrawHost (the API) ----

    @Override
    public Registration entityAppearance(int priority, EntityAppearance.Provider provider) {
        return ENTITY.add(priority, provider, owner());
    }

    @Override
    public Registration nameLabelDecor(int priority, NameLabelDecor.Provider provider) {
        return LABEL.add(priority, provider, owner());
    }

    @Override
    public Registration itemAppearance(int priority, ItemAppearance.Provider provider) {
        return ITEM.add(priority, provider, owner());
    }

    @Override
    public Registration worldDraw(WorldDraw.Layer layer, int priority, WorldDraw.Drawer drawer) {
        if (layer == null) {
            throw new IllegalArgumentException("WorldDraw: the layer is null");
        }
        return WORLD[layer.ordinal()].add(priority, drawer, owner());
    }

    @Override
    public Registration fogParams(int priority, FogParams.Provider provider) {
        return FOG.add(priority, provider, owner());
    }

    @Override
    public Registration skyColor(int priority, SkyColor.Provider provider) {
        return SKY.add(priority, provider, owner());
    }

    @Override
    public Registration blockHighlight(int priority, BlockHighlight.Provider provider) {
        return HIGHLIGHT.add(priority, provider, owner());
    }

    @Override
    public Registration blockModelRule(BlockModelRule rule) {
        return BlockRules.add(rule, owner());
    }

    // ---- what the Bridge asks for ----

    /** Recomputes what the Bridge asks for: nothing registered, nothing asked. */
    private static void changed() {
        boolean entities = !ENTITY.isEmpty() || !LABEL.isEmpty();
        EntityLooks.setActive(entities);
        ItemLooks.setActive(!ITEM.isEmpty());
        FrameLook.setActive(!FOG.isEmpty() || !SKY.isEmpty() || !HIGHLIGHT.isEmpty());
        int bits = 0;
        for (int i = 0; i < WORLD.length; i++) {
            if (!WORLD[i].isEmpty()) {
                bits |= 1 << i;
            }
        }
        if (!ENTITY.isEmpty()) {
            bits |= 1 << WorldLayers.AFTER_ENTITIES; // the outlines
        }
        WorldLayers.setWanted(bits);
    }

    // ---- the Bridge's questions (game thread) ----

    /** The providers' part of an entity's look, after the older events filled {@code out}. */
    public static void entityLook(Object entity, EntityLook out) {
        Providers.Entry[] ps = ENTITY.items;
        if (ps.length > 0) {
            EntityAppearance a = APPEARANCE;
            a.reset();
            if (out.visibility == EntityLook.HIDDEN) {
                a.hidden();
            } else if (out.visibility == EntityLook.GHOST) {
                a.ghost(out.ghostAlpha);
            }
            a.tint(out.tint);
            boolean timed = profiling();
            for (Providers.Entry e : ps) {
                long t0 = timed ? System.nanoTime() : 0L;
                try {
                    ((EntityAppearance.Provider) e.provider).appearance((Entity) entity, a);
                } catch (Throwable t) {
                    ENTITY.fail(e, t);
                }
                if (timed) {
                    Owners.profile(e.owner, HOOKS, System.nanoTime() - t0);
                }
            }
            out.visibility = a.visibility().ordinal();
            out.ghostAlpha = a.ghostAlpha();
            out.tint = a.tint();
            out.tintOverDamage = a.tintOverDamage();
            out.outline = a.outline();
            out.hiddenParts = a.hiddenParts();
            out.scale = a.scale();
            if (out.outline != 0 && out.visibility != EntityLook.HIDDEN) {
                outlines = true;
            }
        }
        Providers.Entry[] ls = LABEL.items;
        if (ls.length > 0 && out.visibility != EntityLook.HIDDEN) {
            NameLabelDecor d = DECOR;
            d.reset();
            boolean timed = profiling();
            for (Providers.Entry e : ls) {
                long t0 = timed ? System.nanoTime() : 0L;
                try {
                    ((NameLabelDecor.Provider) e.provider).decorate((Entity) entity, d);
                } catch (Throwable t) {
                    LABEL.fail(e, t);
                }
                if (timed) {
                    Owners.profile(e.owner, HOOKS, System.nanoTime() - t0);
                }
            }
            out.labelStyle = LabelStyles.slot(d.style());
            out.labelBefore = d.before();
            out.labelAfter = d.after();
            out.labelLine2 = d.secondLine();
        }
    }

    /** A stack's look in its context. */
    public static void itemLook(Object stack, ItemLook out) {
        Providers.Entry[] ps = ITEM.items;
        if (ps.length == 0) {
            return;
        }
        ItemAppearance a = ITEM_OUT;
        a.reset(CONTEXTS[out.context], (IBakedModel) out.model);
        boolean timed = profiling();
        for (Providers.Entry e : ps) {
            long t0 = timed ? System.nanoTime() : 0L;
            try {
                ((ItemAppearance.Provider) e.provider).appearance((ItemStack) stack, a);
            } catch (Throwable t) {
                ITEM.fail(e, t);
            }
            if (timed) {
                Owners.profile(e.owner, HOOKS, System.nanoTime() - t0);
            }
        }
        out.model = a.model();
        out.glint = a.glint().ordinal();
        out.tint = a.tint();
    }

    /** One part of the frame's values ({@link FrameLook#part}). */
    public static void frameLook(FrameLook out) {
        switch (out.part) {
            case FrameLook.FOG -> fog(out);
            case FrameLook.SKY -> sky(out);
            case FrameLook.HIGHLIGHT -> highlight(out);
            default -> {}
        }
    }

    private static void fog(FrameLook out) {
        FogParams f = FOG_OUT;
        f.reset(out.fogStart, out.fogEnd, out.fogColor);
        for (Providers.Entry e : FOG.items) {
            long t0 = System.nanoTime();
            try {
                ((FogParams.Provider) e.provider).fog(f);
            } catch (Throwable t) {
                FOG.fail(e, t);
            }
            Owners.charge(e.owner, HOOKS, System.nanoTime() - t0);
        }
        out.fogStart = f.start();
        out.fogEnd = Math.max(f.start(), f.end());
        out.fogColor = f.color();
    }

    private static void sky(FrameLook out) {
        SkyColor s = SKY_OUT;
        s.reset(out.skyColor);
        for (Providers.Entry e : SKY.items) {
            long t0 = System.nanoTime();
            try {
                ((SkyColor.Provider) e.provider).sky(s);
            } catch (Throwable t) {
                SKY.fail(e, t);
            }
            Owners.charge(e.owner, HOOKS, System.nanoTime() - t0);
        }
        out.skyColor = s.color();
    }

    private static void highlight(FrameLook out) {
        BlockHighlight h = HIGHLIGHT_OUT;
        h.reset();
        for (Providers.Entry e : HIGHLIGHT.items) {
            long t0 = System.nanoTime();
            try {
                ((BlockHighlight.Provider) e.provider).highlight(h);
            } catch (Throwable t) {
                HIGHLIGHT.fail(e, t);
            }
            Owners.charge(e.owner, HOOKS, System.nanoTime() - t0);
        }
        out.highlightShown = h.shown();
        out.highlightColor = h.color();
        out.highlightWidth = h.width();
    }

    /**
     * Whether a world layer has anything to draw this frame (its drawers, or the outlines after the
     * entities): without, the Loader opens no recording for it.
     */
    public static boolean hasWork(int layer) {
        return !WORLD[layer].isEmpty() || layer == WorldLayers.AFTER_ENTITIES && outlines;
    }

    /** The drawers of a layer, inside the recording the Loader opened. */
    public static void drawLayer(int layer, float partialTicks) {
        Providers.Entry[] ds = WORLD[layer].items;
        for (int i = 0; i < ds.length; i++) {
            Providers.Entry e = ds[i];
            if (i > 0) {
                LoaderRender.INSTANCE.nextSession(); // what the previous one left does not carry
            }
            Owners.drawing(e.owner);
            long t0 = System.nanoTime();
            try {
                ((WorldDraw.Drawer) e.provider).draw(partialTicks);
            } catch (Throwable t) {
                WORLD[layer].fail(e, t);
            }
            Owners.charge(e.owner, WORLD_PHASE, System.nanoTime() - t0);
            Owners.drawing(-1);
        }
        if (layer == WorldLayers.AFTER_ENTITIES && outlines) {
            outlines = false;
            Outlines.draw();
        }
    }

    /** Whether the per-mod profiler measures now (the per-entity providers are timed then). */
    private static boolean profiling() {
        return ModProfile.active;
    }

    /** A block's rule on the chunk build threads, or null (see {@link BlockRules#model}). */
    public static Object blockModel(Object state) {
        return BlockRules.model(state);
    }
}
