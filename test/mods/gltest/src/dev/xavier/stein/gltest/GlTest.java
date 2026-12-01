/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.gltest;

import dev.xavier.stein.loader.api.SteinMod;

import net.minecraft.client.renderer.GlStateManager;

/**
 * Test mod that draws with the game's GL state cache directly: the Loader must leave it out under
 * Stein GFX, listed as incompatible with "GlStateManager" as the reason (D20). Never loaded.
 */
public final class GlTest implements SteinMod {

    @Override
    public void onOverlay(float partialTicks) {
        GlStateManager.enableBlend();
    }
}
