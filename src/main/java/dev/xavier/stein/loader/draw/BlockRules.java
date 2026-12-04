/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.draw;

import dev.xavier.stein.bridge.core.Log;
import dev.xavier.stein.bridge.hooks.GameHooks;
import dev.xavier.stein.loader.Owners;
import dev.xavier.stein.loader.api.draw.BlockModelRule;
import dev.xavier.stein.loader.api.draw.Registration;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The {@link BlockModelRule}s, compiled for the chunk build threads: the property names and values
 * of each rule are resolved once, on the game thread, into the block's own property and value
 * objects, so matching a block state is a few identity comparisons with no game state read.
 *
 * <p>The table is copied on every change and published whole (a volatile field): the build threads
 * read a table that never changes under them. The block itself is marked for the Bridge's model
 * hook (a field on the Block), so blocks without rules never reach here. The mark is the rules' own
 * (source {@code BlockRules}): a resource reload, the visual options or another mod unmarking the
 * same block never takes it away.
 *
 * <p>Each rule belongs to the mod that registered it: while that mod is off, its rules leave the
 * table and the loaded chunks are built again without them.
 */
final class BlockRules {

    /** A rule with its properties resolved. */
    private static final class Compiled implements Registration {
        final BlockModelRule rule;
        final String ownerId;
        final IProperty<?>[] properties;
        final Object[] values;

        /** False when a property or value does not exist on the block: it never matches. */
        final boolean valid;

        Compiled(
                BlockModelRule rule,
                String ownerId,
                IProperty<?>[] properties,
                Object[] values,
                boolean valid) {
            this.rule = rule;
            this.ownerId = ownerId;
            this.properties = properties;
            this.values = values;
            this.valid = valid;
        }

        @Override
        public void remove() {
            BlockRules.remove(this);
        }

        boolean matches(IBlockState state) {
            if (!valid) {
                return false;
            }
            for (int i = 0; i < properties.length; i++) {
                if (state.getValue(properties[i]) != values[i]) {
                    return false;
                }
            }
            return true;
        }
    }

    private static volatile Map<Block, Compiled[]> table = new IdentityHashMap<>();

    /** Every rule, turned-off mods' included, in registration order (guarded by the class). */
    private static final List<Compiled> ALL = new ArrayList<>();

    private BlockRules() {}

    static Registration add(BlockModelRule rule, int owner) {
        if (rule == null) {
            throw new IllegalArgumentException("BlockModelRule is null");
        }
        Compiled c = compile(rule, Owners.id(owner));
        synchronized (BlockRules.class) {
            ALL.add(c);
            publish();
        }
        GameHooks.watchBlockModel(BlockRules.class, rule.block(), true);
        rebuild();
        return c;
    }

    private static void remove(Compiled c) {
        synchronized (BlockRules.class) {
            if (!ALL.remove(c)) {
                return;
            }
            publish();
            unwatchIfUnused(c.rule.block());
        }
        rebuild();
    }

    /**
     * The rules' mark on a block with no rule left goes (holding the class lock); other sources'
     * marks on it (another mod's model hook, the visual options) stay.
     */
    private static void unwatchIfUnused(Block block) {
        for (Compiled other : ALL) {
            if (other.rule.block() == block) {
                return;
            }
        }
        GameHooks.watchBlockModel(BlockRules.class, block, false);
    }

    /** The mods turned off now changed: the table follows, and the chunks are built again. */
    static void refresh() {
        boolean changed;
        synchronized (BlockRules.class) {
            Map<Block, Compiled[]> was = table;
            publish();
            changed = !same(was, table);
        }
        if (changed) {
            rebuild();
        }
    }

    /** Removes every rule of the owner (a mod that failed while starting). */
    static void removeOwner(String ownerId) {
        synchronized (BlockRules.class) {
            List<Block> blocks = new ArrayList<>();
            for (Compiled c : ALL) {
                if (c.ownerId.equals(ownerId)) {
                    blocks.add(c.rule.block());
                }
            }
            if (!ALL.removeIf(c -> c.ownerId.equals(ownerId))) {
                return;
            }
            publish();
            for (Block b : blocks) {
                unwatchIfUnused(b);
            }
        }
        rebuild();
    }

    /** Builds the table from the rules of the mods that are on (holding the class lock). */
    private static void publish() {
        Set<String> off = Owners.off();
        Map<Block, Compiled[]> t = new IdentityHashMap<>();
        for (Compiled c : ALL) {
            if (off.contains(c.ownerId)) {
                continue;
            }
            Compiled[] old = t.get(c.rule.block());
            Compiled[] now = old == null ? new Compiled[1] : Arrays.copyOf(old, old.length + 1);
            now[now.length - 1] = c;
            t.put(c.rule.block(), now);
        }
        table = t;
    }

    private static boolean same(Map<Block, Compiled[]> a, Map<Block, Compiled[]> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (Map.Entry<Block, Compiled[]> e : a.entrySet()) {
            if (!Arrays.equals(e.getValue(), b.get(e.getKey()))) {
                return false;
            }
        }
        return true;
    }

    /** Resolves the rule's property names and values on the block (game thread). */
    private static Compiled compile(BlockModelRule rule, String ownerId) {
        int n = rule.conditions();
        IProperty<?>[] props = new IProperty<?>[n];
        Object[] values = new Object[n];
        boolean valid = true;
        for (int i = 0; i < n && valid; i++) {
            IProperty<?> p = property(rule.block(), rule.property(i));
            Object v = p == null ? null : value(p, rule.value(i));
            if (v == null) {
                Log.info(
                        "loader",
                        "BlockModelRule: "
                                + rule.block().getUnlocalizedName()
                                + " has no "
                                + rule.property(i)
                                + "="
                                + rule.value(i)
                                + "; the rule never matches");
                valid = false;
            }
            props[i] = p;
            values[i] = v;
        }
        return new Compiled(rule, ownerId, props, values, valid);
    }

    private static IProperty<?> property(Block block, String name) {
        for (IProperty<?> p : block.getBlockState().getProperties()) {
            if (p.getName().equals(name)) {
                return p;
            }
        }
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object value(IProperty p, String name) {
        for (Object v : p.getAllowedValues()) {
            if (p.getName((Comparable) v).equals(name)) {
                return v;
            }
        }
        return null;
    }

    /** How many times {@link #rebuild} rebuilt the chunks (the Loader avoids a second rebuild). */
    static int rebuilds;

    /** The loaded chunks are built again with the new rules. */
    private static void rebuild() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.renderGlobal != null && mc.theWorld != null) {
            mc.renderGlobal.loadRenderers();
            rebuilds++;
        }
    }

    /**
     * On a chunk build thread: the model for {@code state} by the first matching rule, {@link
     * GameHooks#NO_BLOCK_MODEL} to leave it out, or null (no rule says anything).
     */
    static Object model(Object state) {
        IBlockState s = (IBlockState) state;
        Compiled[] cs = table.get(s.getBlock());
        if (cs == null) {
            return null;
        }
        for (Compiled c : cs) {
            if (c.matches(s)) {
                if (c.rule.isHidden()) {
                    return GameHooks.NO_BLOCK_MODEL;
                }
                if (c.rule.model() != null) {
                    return c.rule.model();
                }
            }
        }
        return null;
    }
}
