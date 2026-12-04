/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.draw;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.draw.spi.DrawHost;

import net.minecraft.block.Block;
import net.minecraft.client.resources.model.IBakedModel;

import java.util.Arrays;

/**
 * A declarative rule for the terrain mesh: blocks of one kind, optionally only in some states, are
 * built with another model, or left out of the mesh.
 *
 * <pre>
 * Registration r = BlockModelRule.forBlock(Blocks.tallgrass)
 *         .when("type", "tall_grass")
 *         .hidden()
 *         .register();
 * </pre>
 *
 * <p>The terrain is built on several threads at once, where no game state may be read and no mod
 * code may run. A rule is therefore data, not code: the block, the property values it matches
 * (compared with what the block state already holds) and the result. It is checked on the chunk
 * build threads only for the blocks that have rules (every other block costs one field read).
 *
 * <p>Registering or removing a rule rebuilds the loaded chunks once. Among the rules of a block,
 * the first registered that matches decides. Immutable; register from the game thread.
 */
@Experimental(since = "0.2.0")
public final class BlockModelRule {

    private final Block block;
    private final String[] names;
    private final String[] values;
    private final IBakedModel model;
    private final boolean hidden;

    private BlockModelRule(
            Block block, String[] names, String[] values, IBakedModel model, boolean hidden) {
        this.block = block;
        this.names = names;
        this.values = values;
        this.model = model;
        this.hidden = hidden;
    }

    /**
     * A rule for every state of {@code block}, with no result yet (it changes nothing until {@link
     * #model} or {@link #hidden}).
     *
     * @param block the block, as the game registers it
     * @return the rule
     */
    public static BlockModelRule forBlock(Block block) {
        if (block == null) {
            throw new IllegalArgumentException("block is null");
        }
        return new BlockModelRule(block, new String[0], new String[0], null, false);
    }

    /**
     * Only the states where a property has a value.
     *
     * @param property the property's name, as in the F3 screen ({@code "facing"}, {@code "type"})
     * @param value its value, as in the F3 screen ({@code "north"}, {@code "tall_grass"})
     * @return a copy with the condition added (all conditions must match)
     */
    public BlockModelRule when(String property, String value) {
        String[] n = Arrays.copyOf(names, names.length + 1);
        String[] v = Arrays.copyOf(values, values.length + 1);
        n[names.length] = property;
        v[values.length] = value;
        return new BlockModelRule(block, n, v, model, hidden);
    }

    /**
     * The matching blocks are built with {@code model}.
     *
     * @param model a baked model you keep (built again after a resource reload, and registered
     *     again then)
     * @return a copy with this result
     */
    public BlockModelRule model(IBakedModel model) {
        return new BlockModelRule(block, names, values, model, false);
    }

    /**
     * The matching blocks are left out of the mesh: not drawn at all (they still exist for the
     * game: collisions, the crosshair, the server).
     *
     * @return a copy with this result
     */
    public BlockModelRule hidden() {
        return new BlockModelRule(block, names, values, null, true);
    }

    /**
     * Registers the rule.
     *
     * @return the handle that removes it
     */
    public Registration register() {
        return DrawHost.INSTANCE.blockModelRule(this);
    }

    /** The block. */
    public Block block() {
        return block;
    }

    /** How many property conditions. */
    public int conditions() {
        return names.length;
    }

    /** The name of condition {@code i}. */
    public String property(int i) {
        return names[i];
    }

    /** The value of condition {@code i}. */
    public String value(int i) {
        return values[i];
    }

    /** The replacement model, or null. */
    public IBakedModel model() {
        return model;
    }

    /** Whether the matching blocks are left out. */
    public boolean isHidden() {
        return hidden;
    }
}
