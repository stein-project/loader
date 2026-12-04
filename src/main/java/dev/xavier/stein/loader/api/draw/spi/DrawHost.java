/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.draw.spi;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.draw.BlockHighlight;
import dev.xavier.stein.loader.api.draw.BlockModelRule;
import dev.xavier.stein.loader.api.draw.EntityAppearance;
import dev.xavier.stein.loader.api.draw.FogParams;
import dev.xavier.stein.loader.api.draw.ItemAppearance;
import dev.xavier.stein.loader.api.draw.NameLabelDecor;
import dev.xavier.stein.loader.api.draw.Registration;
import dev.xavier.stein.loader.api.draw.SkyColor;
import dev.xavier.stein.loader.api.draw.WorldDraw;

import java.util.ServiceLoader;

/**
 * Whoever applies the drawing descriptions: the Stein Loader.
 *
 * <p><b>Not for mods.</b> Mods call {@code EntityAppearance.register}, {@code WorldDraw.register}
 * and the like; those relay to here, so the API names no Loader or Bridge class. {@link #INSTANCE}
 * is a constant with one implementation: the JIT inlines the call.
 */
@Experimental(since = "0.2.0")
public interface DrawHost {

    /**
     * The Loader's implementation, found through ServiceLoader
     * (META-INF/services/dev.xavier.stein.loader.api.draw.spi.DrawHost).
     */
    DrawHost INSTANCE = load();

    private static DrawHost load() {
        for (DrawHost h : ServiceLoader.load(DrawHost.class, DrawHost.class.getClassLoader())) {
            return h;
        }
        throw new IllegalStateException(
                "Stein Loader not found: the API only works inside the game");
    }

    /** See {@link EntityAppearance#register(int, EntityAppearance.Provider)}. */
    Registration entityAppearance(int priority, EntityAppearance.Provider provider);

    /** See {@link NameLabelDecor#register(int, NameLabelDecor.Provider)}. */
    Registration nameLabelDecor(int priority, NameLabelDecor.Provider provider);

    /** See {@link ItemAppearance#register(int, ItemAppearance.Provider)}. */
    Registration itemAppearance(int priority, ItemAppearance.Provider provider);

    /** See {@link WorldDraw#register(WorldDraw.Layer, int, WorldDraw.Drawer)}. */
    Registration worldDraw(WorldDraw.Layer layer, int priority, WorldDraw.Drawer drawer);

    /** See {@link FogParams#register(int, FogParams.Provider)}. */
    Registration fogParams(int priority, FogParams.Provider provider);

    /** See {@link SkyColor#register(int, SkyColor.Provider)}. */
    Registration skyColor(int priority, SkyColor.Provider provider);

    /** See {@link BlockHighlight#register(int, BlockHighlight.Provider)}. */
    Registration blockHighlight(int priority, BlockHighlight.Provider provider);

    /** See {@link BlockModelRule#register()}. */
    Registration blockModelRule(BlockModelRule rule);
}
