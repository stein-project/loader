/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.drawtest;

import dev.xavier.stein.loader.api.SteinMod;

/**
 * Test mod for the drawing descriptions (does not go to the player; the Loader build assembles it
 * into build/test-mods).
 *
 * <p>Always: the older per-entity events (hide, ghost, color) answered with "no change", counting
 * how many times each is asked per frame, which is what the frame's entity look cuts to one. It
 * loads on Loaders without the descriptions too, for an A/B against them.
 *
 * <p>With {@code -Ddrawtest.scenes=true}: every description in use ({@link DrawScenes}): entity
 * appearances, label decorations, item appearances, every world layer, fog, sky, block highlight
 * and a block model rule.
 *
 * <p>Every 5 seconds the counts per frame go to the console as {@code [drawtest]} lines.
 */
public final class DrawTest implements SteinMod {

    private static final boolean SCENES = Boolean.getBoolean("drawtest.scenes");
    private static final long REPORT_NS = 5_000_000_000L;

    private long frames;
    private long hides;
    private long ghosts;
    private long colors;
    private long last = System.nanoTime();

    @Override
    public void afterStartGame() {
        if (SCENES) {
            DrawScenes.register();
        }
    }

    @Override
    public boolean onHideEntity(Object entity) {
        hides++;
        return false;
    }

    @Override
    public boolean onGhostEntity(Object entity) {
        ghosts++;
        return false;
    }

    @Override
    public int onEntityColor(Object entity, int color) {
        colors++;
        return color;
    }

    @Override
    public void onOverlay(float partialTicks) {
        frames++;
        long now = System.nanoTime();
        if (now - last < REPORT_NS || frames == 0) {
            return;
        }
        last = now;
        double f = frames;
        String scenes = SCENES ? DrawScenes.report(f) : "";
        System.out.printf(
                "[drawtest] %d frames: per frame hide %.1f ghost %.1f color %.1f%s%n",
                frames, hides / f, ghosts / f, colors / f, scenes);
        frames = 0;
        hides = 0;
        ghosts = 0;
        colors = 0;
    }
}
