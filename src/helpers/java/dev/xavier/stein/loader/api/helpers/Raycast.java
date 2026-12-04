/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Game;
import dev.xavier.stein.loader.api.Targeting;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Who and what is on the line of aim: every entity on it, nearest first, and the block that stops
 * it — with options for looking farther (a reach, living entities only, a bigger box around distant
 * targets, blocks the line goes through).
 *
 * <p>The same test as the game's aiming (getMouseOver), without stopping at the first entity. To
 * hit what it finds, {@link Targeting#attack}; what the game aims at right now is {@link
 * Targeting#pointedEntity}.
 *
 * <p>Built only on the public API ({@link Game#partialTicks}, {@link Targeting#attackReach}) and
 * the game's own classes. Call from the game thread.
 */
@Experimental(since = "0.2.0")
public final class Raycast {

    private static final int MAX_Y = 255;

    private Raycast() {}

    /** An entity crossed by the aim ray. */
    public static final class Hit {
        /** The entity (Entity). */
        public final Object entity;

        /**
         * Distance from the eye to where the ray enters its box; 0 if the eye is inside the box.
         */
        public final double distance;

        /** Where the ray enters the box (the eye, if it is inside). */
        public final double x;

        /** See {@link #x}. */
        public final double y;

        /** See {@link #x}. */
        public final double z;

        /**
         * A hit (made by the search; mods only read it).
         *
         * @param entity the entity
         * @param distance from the eye to where the ray enters its box
         * @param x where the ray enters the box
         * @param y where the ray enters the box
         * @param z where the ray enters the box
         */
        Hit(Object entity, double distance, double x, double y, double z) {
            this.entity = entity;
            this.distance = distance;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    /** The result of a search ({@link #of}). */
    public static final class Ray {
        /** The entities on the ray, from nearest to farthest (an unmodifiable list). */
        public final List<Hit> hits;

        /**
         * Distance to the first block the ray hits, or {@link Double#POSITIVE_INFINITY} if none
         * within reach. In the game, an entity behind a block is not aimed at: compare {@code
         * hit.distance < blockDistance}.
         */
        public final double blockDistance;

        /** The reach used. */
        public final double reach;

        /**
         * The block that stopped the ray ({@code "minecraft:stone"}), or null if none stopped it
         * within reach.
         */
        public final String blockId;

        /** Where that block is (valid only when {@link #blockId} != null). */
        public final int blockX;

        /** See {@link #blockX}. */
        public final int blockY;

        /** See {@link #blockX}. */
        public final int blockZ;

        /**
         * A ray (made by the search; mods only read it).
         *
         * @param hits the entities on the ray, nearest first
         * @param blockDistance the distance to the first block, or infinity
         * @param reach the reach used
         * @param blockId the block that stopped the ray, or null
         * @param blockX the block's x
         * @param blockY the block's y
         * @param blockZ the block's z
         */
        Ray(
                List<Hit> hits,
                double blockDistance,
                double reach,
                String blockId,
                int blockX,
                int blockY,
                int blockZ) {
            this.hits = Collections.unmodifiableList(hits);
            this.blockDistance = blockDistance;
            this.reach = reach;
            this.blockId = blockId;
            this.blockX = blockX;
            this.blockY = blockY;
            this.blockZ = blockZ;
        }

        /** The first entity before any block, or null. */
        public Hit first() {
            return hits.isEmpty() || hits.get(0).distance >= blockDistance ? null : hits.get(0);
        }
    }

    /**
     * Which blocks the ray passes through instead of stopping. It receives the block id ({@code
     * "minecraft:leaves"}); combine with {@link #or}. Blocks without collision (flower, tall grass,
     * vine) and liquids never stop the ray, as in the game.
     */
    @FunctionalInterface
    public interface BlockFilter {
        /**
         * Whether the ray goes through this block.
         *
         * @param blockId the block id ({@code "minecraft:leaves"})
         * @return true to pass through, false to stop there
         */
        boolean passes(String blockId);

        /**
         * A filter that passes what this one or {@code other} passes.
         *
         * @param other the other filter
         * @return the combined filter
         */
        default BlockFilter or(BlockFilter other) {
            return id -> passes(id) || other.passes(id);
        }
    }

    /**
     * Foliage: leaves, bushes, plants, mushrooms and lily pads — what only gets in the way of the
     * view.
     */
    public static final BlockFilter FOLIAGE =
            ids(
                    "leaves",
                    "leaves2",
                    "tallgrass",
                    "deadbush",
                    "yellow_flower",
                    "red_flower",
                    "double_plant",
                    "sapling",
                    "vine",
                    "brown_mushroom",
                    "red_mushroom",
                    "waterlily",
                    "wheat",
                    "carrots",
                    "potatoes",
                    "nether_wart",
                    "reeds",
                    "melon_stem",
                    "pumpkin_stem",
                    "web");

    /** Glass: blocks, panes and the coloured versions. */
    public static final BlockFilter GLASS =
            ids("glass", "stained_glass", "glass_pane", "stained_glass_pane");

    /** A filter by ids (with or without the "minecraft:"). */
    public static BlockFilter ids(String... ids) {
        Set<String> set = new HashSet<>();
        for (String id : ids) {
            set.add(id.indexOf(':') >= 0 ? id : "minecraft:" + id);
        }
        return set::contains;
    }

    /**
     * A search along the line of aim with options, for {@link #of(Query)}. Left untouched, it is
     * {@link #of(double)} with the attack reach.
     *
     * <pre>
     * Raycast.Hit target = Raycast.of(Raycast.query()
     *         .reach(32).living().margin(0.3).passThrough(Raycast.FOLIAGE)).first();
     * </pre>
     */
    public static final class Query {
        /** Reach in blocks from the eye; NaN = the game's attack reach. */
        public double reach = Double.NaN;

        /** Only living entities (player, mob, animal) that have not died. */
        public boolean living;

        /** Without the invisible ones. */
        public boolean visibleOnly;

        /**
         * Each entity's box enlarged by this on every side; NaN = the game's collision border
         * (0.1).
         */
        public double margin = Double.NaN;

        /** Blocks the ray passes through; null = none. */
        public BlockFilter passThrough;

        /** Removes from the list whoever is behind the block that stopped the ray. */
        public boolean cutAtBlock;

        /** Never included (the camera is always outside). */
        public final List<Object> excluded = new ArrayList<>();

        /** A query with the game's defaults; {@link Raycast#query()} does the same. */
        public Query() {}

        /**
         * Sets {@link #reach}.
         *
         * @param blocks reach in blocks from the eye
         * @return this query, for chaining
         */
        public Query reach(double blocks) {
            reach = blocks;
            return this;
        }

        /**
         * Sets {@link #living}.
         *
         * @return this query, for chaining
         */
        public Query living() {
            living = true;
            return this;
        }

        /**
         * Sets {@link #visibleOnly}.
         *
         * @return this query, for chaining
         */
        public Query visibleOnly() {
            visibleOnly = true;
            return this;
        }

        /**
         * Sets {@link #margin}.
         *
         * @param blocks how much each box grows on every side
         * @return this query, for chaining
         */
        public Query margin(double blocks) {
            margin = blocks;
            return this;
        }

        /**
         * Adds blocks the ray passes through ({@link #passThrough}, combined with {@link
         * BlockFilter#or}).
         *
         * @param filter the blocks to pass through
         * @return this query, for chaining
         */
        public Query passThrough(BlockFilter filter) {
            passThrough = passThrough == null ? filter : passThrough.or(filter);
            return this;
        }

        /**
         * Sets {@link #cutAtBlock}.
         *
         * @return this query, for chaining
         */
        public Query cutAtBlock() {
            cutAtBlock = true;
            return this;
        }

        /**
         * Adds an entity that is never included ({@link #excluded}); null is ignored.
         *
         * @param entity the entity to leave out
         * @return this query, for chaining
         */
        public Query exclude(Object entity) {
            if (entity != null) {
                excluded.add(entity);
            }
            return this;
        }
    }

    /** A new search, with the game's defaults. */
    public static Query query() {
        return new Query();
    }

    /**
     * All the entities on the line of aim up to {@code reach} blocks from the eye, in order of
     * distance — the same ones the game would consider for aiming (those that collide, no
     * spectators; each one's box with the collision border), at the frame's interpolated position.
     * Blocks do not cut the list: see {@link Ray#blockDistance}.
     *
     * @param reach in blocks from the eye
     * @return the ray
     */
    public static Ray of(double reach) {
        return of(query().reach(reach));
    }

    /**
     * {@link #of(double)} with the game's attack reach ({@link Targeting#attackReach}).
     *
     * @return the ray
     */
    public static Ray of() {
        return of(Targeting.attackReach());
    }

    /**
     * The search with options ({@link Query}): living only, a larger box for distant targets,
     * blocks that do not stop the ray. The ray walks block by block, and each block with collision
     * is tested by its shape (slab, stairs, fence), as in the game.
     *
     * @param q the options
     * @return the ray
     */
    public static Ray of(Query q) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        double reach = Double.isNaN(q.reach) ? Targeting.attackReach() : q.reach;
        List<Hit> hits = new ArrayList<>();
        if (viewer == null || mc.theWorld == null) {
            return new Ray(hits, Double.POSITIVE_INFINITY, reach, null, 0, 0, 0);
        }
        float pt = Game.partialTicks();
        Vec3 eye = viewer.getPositionEyes(pt);
        Vec3 look = viewer.getLook(pt);
        Vec3 end = eye.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);

        BlockHit block = firstBlock(mc.theWorld, eye, end, q.passThrough);
        double blockDistance = block == null ? Double.POSITIVE_INFINITY : block.distance;

        AxisAlignedBB area =
                viewer.getEntityBoundingBox()
                        .addCoord(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach)
                        .expand(1.0, 1.0, 1.0);
        if (!Double.isNaN(q.margin) && q.margin > 1.0) {
            area = area.expand(q.margin, q.margin, q.margin);
        }
        List<Entity> near =
                mc.theWorld.getEntitiesInAABBexcluding(
                        viewer,
                        area,
                        e ->
                                e != null
                                        && e.canBeCollidedWith()
                                        && !(e instanceof EntityPlayer
                                                && ((EntityPlayer) e).isSpectator()));
        for (Entity e : near) {
            if (q.living && !(e instanceof EntityLivingBase l && l.isEntityAlive())
                    || q.visibleOnly && e.isInvisible()
                    || !q.excluded.isEmpty() && q.excluded.contains(e)) {
                continue;
            }
            double border = Double.isNaN(q.margin) ? e.getCollisionBorderSize() : q.margin;
            AxisAlignedBB box = e.getEntityBoundingBox().expand(border, border, border);
            if (box.isVecInside(eye)) {
                hits.add(new Hit(e, 0.0, eye.xCoord, eye.yCoord, eye.zCoord));
                continue;
            }
            MovingObjectPosition m = box.calculateIntercept(eye, end);
            if (m != null) {
                double d = eye.distanceTo(m.hitVec);
                if (!q.cutAtBlock || d < blockDistance) {
                    hits.add(new Hit(e, d, m.hitVec.xCoord, m.hitVec.yCoord, m.hitVec.zCoord));
                }
            }
        }
        hits.sort((x, y) -> Double.compare(x.distance, y.distance));
        return block == null
                ? new Ray(hits, blockDistance, reach, null, 0, 0, 0)
                : new Ray(hits, blockDistance, reach, block.id, block.x, block.y, block.z);
    }

    // ---- the first block that stops the ray ----

    /** The block that stopped the ray. */
    private record BlockHit(String id, int x, int y, int z, double distance) {}

    /**
     * Walks cell by cell along the line (the Amanatides and Woo grid traversal), looking only at
     * the cells the segment crosses. In a cell with a colliding block the filter does not let
     * through, the shape of the block itself decides (the game's collisionRayTrace: slab, stair,
     * fence). Like the game's aiming ray, blocks without a collision box (flower, tall grass) and
     * liquids stop nothing. Without a filter, it gives the same block as the game's aiming.
     */
    private static BlockHit firstBlock(World world, Vec3 from, Vec3 to, BlockFilter pass) {
        double x0 = from.xCoord;
        double y0 = from.yCoord;
        double z0 = from.zCoord;
        double dx = to.xCoord - x0;
        double dy = to.yCoord - y0;
        double dz = to.zCoord - z0;
        int x = floor(x0);
        int y = floor(y0);
        int z = floor(z0);
        int stepX = dx > 0 ? 1 : dx < 0 ? -1 : 0;
        int stepY = dy > 0 ? 1 : dy < 0 ? -1 : 0;
        int stepZ = dz > 0 ? 1 : dz < 0 ? -1 : 0;
        // At what fraction of the segment (0 to 1) the ray crosses the next cell wall on each axis,
        // and how far it travels between one wall and the next.
        double tMaxX = tMax(stepX, x, x0, dx);
        double tMaxY = tMax(stepY, y, y0, dy);
        double tMaxZ = tMax(stepZ, z, z0, dz);
        double tDeltaX = tDelta(stepX, dx);
        double tDeltaY = tDelta(stepY, dy);
        double tDeltaZ = tDelta(stepZ, dz);
        int budget = (int) (Math.abs(dx) + Math.abs(dy) + Math.abs(dz)) + 4;
        for (int i = 0; i <= budget; i++) {
            BlockHit h = testBlock(world, x, y, z, from, to, pass);
            if (h != null) {
                return h;
            }
            if (tMaxX < tMaxY && tMaxX < tMaxZ) {
                if (tMaxX > 1) {
                    break;
                }
                x += stepX;
                tMaxX += tDeltaX;
            } else if (tMaxY < tMaxZ) {
                if (tMaxY > 1) {
                    break;
                }
                y += stepY;
                tMaxY += tDeltaY;
            } else {
                if (tMaxZ > 1) {
                    break;
                }
                z += stepZ;
                tMaxZ += tDeltaZ;
            }
        }
        return null;
    }

    private static double tMax(int step, int cell, double origin, double delta) {
        return step == 0
                ? Double.POSITIVE_INFINITY
                : (step > 0 ? cell + 1 - origin : origin - cell) / Math.abs(delta);
    }

    private static double tDelta(int step, double delta) {
        return step == 0 ? Double.POSITIVE_INFINITY : 1.0 / Math.abs(delta);
    }

    private static BlockHit testBlock(
            World world, int x, int y, int z, Vec3 from, Vec3 to, BlockFilter pass) {
        if (y < 0 || y > MAX_Y) {
            return null;
        }
        BlockPos pos = new BlockPos(x, y, z);
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (block.getMaterial() == Material.air
                || !block.canCollideCheck(state, false)
                || block.getCollisionBoundingBox(world, pos, state) == null) {
            return null;
        }
        Object name = Block.blockRegistry.getNameForObject(block);
        String id = name == null ? "" : name.toString();
        if (pass != null && pass.passes(id)) {
            return null;
        }
        MovingObjectPosition m = block.collisionRayTrace(world, pos, from, to);
        return m == null ? null : new BlockHit(id, x, y, z, from.distanceTo(m.hitVec));
    }

    private static int floor(double v) {
        return (int) Math.floor(v);
    }
}
