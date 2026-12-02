/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.event;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Profiler;

import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;

/**
 * The Tab list is about to be drawn (GuiPlayerTabOverlay.renderPlayerlist). Cancel and draw your
 * own in its place.
 *
 * <p>Replaces {@code SteinMod.onPlayerList}.
 *
 * <p><b>Contract.</b> Fires before the game acts, on the game thread; the first listener that
 * cancels ends it: the ones after it do not hear it.
 */
@Experimental(since = "0.2.0")
@EventContract(
        phase = Phase.PRE,
        capabilities = {Capability.CANCEL, Capability.DRAW},
        chain = Chain.FIRST_WINS)
public final class PlayerListDraw extends CancellableEvent {

    static final Point<PlayerListDraw> POINT =
            new Point<>(
                    PlayerListDraw.class,
                    PlayerListDraw::new,
                    Point.OWNED | Point.TIMED | Point.DRAWS,
                    Profiler.Phase.HUD.ordinal());

    GuiPlayerTabOverlay overlay;
    int width;
    Scoreboard scoreboard;
    ScoreObjective objective;

    PlayerListDraw() {}

    void set(
            GuiPlayerTabOverlay overlay,
            int width,
            Scoreboard scoreboard,
            ScoreObjective objective) {
        this.overlay = overlay;
        this.width = width;
        this.scoreboard = scoreboard;
        this.objective = objective;
    }

    @Override
    void clear() {
        this.overlay = null;
        this.scoreboard = null;
        this.objective = null;
    }

    /** Returns the game's Tab list. */
    public GuiPlayerTabOverlay overlay() {
        return overlay;
    }

    /** Returns the screen's scaled width. */
    public int width() {
        return width;
    }

    /** Returns the scoreboard. */
    public Scoreboard scoreboard() {
        return scoreboard;
    }

    /** Returns the Tab list objective, or null. */
    public ScoreObjective objective() {
        return objective;
    }
}
