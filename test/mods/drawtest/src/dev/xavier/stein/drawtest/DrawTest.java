/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.drawtest;

import dev.xavier.stein.loader.api.SteinMod;
import dev.xavier.stein.loader.api.draw.EntityAppearance;
import dev.xavier.stein.loader.api.event.Events;
import dev.xavier.stein.loader.api.event.GameStarted;
import dev.xavier.stein.loader.api.event.HudDraw;

/**
 * Test mod for the drawing descriptions (does not go to the player; the Loader build assembles it
 * into build/test-mods).
 *
 * <p>Always: an entity appearance that changes nothing, counting how many times it is asked per
 * frame (once per entity drawn).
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
    private long looks;
    private long last = System.nanoTime();

    public DrawTest() {
        EntityAppearance.register((entity, out) -> looks++);
        Events.on(
                GameStarted.class,
                e -> {
                    if (SCENES) {
                        DrawScenes.register();
                    }
                });
        Events.on(HudDraw.UnderGrid.class, e -> report());
    }

    private void report() {
        frames++;
        long now = System.nanoTime();
        if (now - last < REPORT_NS || frames == 0) {
            return;
        }
        last = now;
        double f = frames;
        String scenes = SCENES ? DrawScenes.report(f) : "";
        System.out.printf(
                "[drawtest] %d frames: per frame look %.1f%s%n", frames, looks / f, scenes);
        frames = 0;
        looks = 0;
    }
}
