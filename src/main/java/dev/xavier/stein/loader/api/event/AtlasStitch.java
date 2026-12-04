/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.client.renderer.texture.TextureMap;

/**
 * The block and item texture atlas is about to be built (TextureMap.loadSprites), on every resource
 * reload: register the extra sprites a mod draws with.
 *
 * <p>Replaces {@code SteinMod.onTextureStitch}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; every listener hears it.
 */
@Experimental(since = "0.2.0")
@EventContract(phase = Phase.PRE, capabilities = Capability.MODIFY, chain = Chain.ALL)
public final class AtlasStitch extends Event {

    static final Point<AtlasStitch> POINT =
            new Point<>(
                    AtlasStitch.class,
                    AtlasStitch::new,
                    Point.OWNED,
                    Profiler.Phase.EVENTS.ordinal());

    TextureMap textureMap;

    AtlasStitch() {}

    void set(TextureMap textureMap) {
        this.textureMap = textureMap;
    }

    @Override
    void clear() {
        this.textureMap = null;
    }

    /** Returns the block and item atlas being built: register extra sprites on it. */
    public TextureMap textureMap() {
        return textureMap;
    }
}
