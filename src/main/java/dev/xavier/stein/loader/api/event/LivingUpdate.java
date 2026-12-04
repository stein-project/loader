/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.client.entity.EntityPlayerSP;

/**
 * The local player's living update (EntityLivingBase.onLivingUpdate, every tick): movement, sprint,
 * jumping. Listen to {@link Pre} or {@link Post}.
 */
@Experimental(since = "0.2.0")
public final class LivingUpdate {

    private LivingUpdate() {}

    /**
     * Before the update.
     *
     * <p><b>Contract.</b> Fires before the game acts, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.PRE, chain = Chain.ALL)
    public static final class Pre extends Event {

        static final Point<LivingUpdate.Pre> POINT =
                new Point<>(
                        LivingUpdate.Pre.class,
                        LivingUpdate.Pre::new,
                        Point.OWNED,
                        Profiler.Phase.TICK.ordinal());

        EntityPlayerSP player;

        Pre() {}

        void set(EntityPlayerSP player) {
            this.player = player;
        }

        @Override
        void clear() {
            this.player = null;
        }

        /** Returns the player. */
        public EntityPlayerSP player() {
            return player;
        }
    }

    /**
     * After the update, before the player's movement is sent to the server.
     *
     * <p><b>Contract.</b> Fires after the game acted, on the game thread; every listener hears it.
     */
    @Experimental(since = "0.2.0")
    @EventContract(phase = Phase.POST, chain = Chain.ALL)
    public static final class Post extends Event {

        static final Point<LivingUpdate.Post> POINT =
                new Point<>(
                        LivingUpdate.Post.class,
                        LivingUpdate.Post::new,
                        Point.OWNED,
                        Profiler.Phase.TICK.ordinal());

        EntityPlayerSP player;

        Post() {}

        void set(EntityPlayerSP player) {
            this.player = player;
        }

        @Override
        void clear() {
            this.player = null;
        }

        /** Returns the player. */
        public EntityPlayerSP player() {
            return player;
        }
    }
}
