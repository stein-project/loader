/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * The work the mods hand to the game thread (api.Tasks): queued from any thread, run at the end of
 * each tick.
 */
final class GameTasks {

    /** A delayed task (Tasks.later): runs once {@code ticksLeft} goes below zero. */
    private static final class Delayed {
        int ticksLeft;
        final Runnable task;

        Delayed(int ticksLeft, Runnable task) {
            this.ticksLeft = ticksLeft;
            this.task = task;
        }
    }

    // Mods' tasks for the game thread (api.Tasks): from any thread into the queue; the end of the
    // tick runs it.
    private static final ConcurrentLinkedQueue<Runnable> GAME_TASKS = new ConcurrentLinkedQueue<>();

    // Tasks.later: only the game thread touches it (it enters through the queue above).
    private static final List<Delayed> LATER = new ArrayList<>();

    private GameTasks() {}

    static void onGameThread(Runnable task) {
        GAME_TASKS.add(task);
    }

    static void later(int ticks, Runnable task) {
        GAME_TASKS.add(() -> LATER.add(new Delayed(ticks, task)));
    }

    /** Runs the queued tasks and the delayed ones for a tick. */
    static void run(Loader loader) {
        // Only what was already in the queue: a task that schedules another does not hold the tick
        // in a loop.
        for (int n = GAME_TASKS.size(); n > 0; n--) {
            Runnable r = GAME_TASKS.poll();
            if (r == null) {
                break;
            }
            try {
                r.run();
            } catch (Throwable e) {
                loader.failLoader("mod task", e);
            }
        }
        for (int i = LATER.size() - 1; i >= 0; i--) {
            Delayed l = LATER.get(i);
            if (--l.ticksLeft < 0) {
                LATER.remove(i);
                try {
                    l.task.run();
                } catch (Throwable e) {
                    loader.failLoader("mod task", e);
                }
            }
        }
    }
}
