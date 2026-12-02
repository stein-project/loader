/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api;

import dev.xavier.stein.loader.api.spi.Host;
import dev.xavier.stein.loader.api.spi.PanelState;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * An option the player tweaks: a button that toggles or cycles through values (left button
 * advances, right goes back), an action, or free text (a field). Options are declarations: the
 * Panel and the HUD editor read and drive them; the color codes as values are in {@code
 * helpers.Colors}.
 *
 * <p>It serves the two places where the player tweaks options: those of a HUD element (in the grid
 * editor) and those of a mod on its {@link Page page}, in the Panel (it was born as HudOption, only
 * for the HUD; the name stayed generic when it started serving the pages too).
 */
public abstract class Option {

    static {
        PanelState.install(new OptionAccess());
    }

    /** Game color codes (0-9, a-f). */
    private static final String CODES = "0123456789abcdef";

    /** How long a click that needs confirmation stays armed. */
    private static final long CONFIRM_NANOS = 3_000_000_000L;

    /** Mouse buttons are stored as negative key codes: button 0 (left) is -100. */
    private static final int MOUSE_KEY_OFFSET = 100;

    /** The text shown for the option (already translated). */
    public final String label;

    /**
     * An option for those who already know what they want: the Panel keeps it behind "More
     * options", in its own section. The default is false — only what was marked goes there.
     */
    private boolean advanced;

    /**
     * An option with this label; the factories ({@link #toggle}, {@link #cycle}...) make every
     * kind.
     */
    Option(String label) {
        this.label = label;
    }

    /**
     * The key that does the same as this option, on its own row ({@link #withKey}); null if none.
     */
    private Key key;

    /**
     * Puts a key picker on the option's own row, next to the control: a click on the key label
     * waits for the next key (Esc gives up), right click clears it. It is the key that turns a
     * feature on and off sitting next to it, without a separate key list. Returns this option, for
     * chaining.
     */
    @Experimental(since = "0.1.19")
    public Option withKey(IntSupplier get, IntConsumer set) {
        key = new Key(label, get, set);
        return this;
    }

    /** The row's check mark ({@link #withCheck}); null if none. */
    private Check check;

    /**
     * A small checkbox on the option's own row, next to the key: a click toggles it, and {@code
     * hint} shows beside it with the mouse over it. For a small choice that belongs to the option
     * (e.g. show the feature in a HUD list), without an extra line in the Panel. Returns this
     * option, for chaining.
     */
    @Experimental(since = "0.1.22")
    public Option withCheck(String hint, BooleanSupplier get, Consumer<Boolean> set) {
        check = new Check(hint, get, set);
        return this;
    }

    /** The row's check mark ({@link #withCheck}), or null. */
    @Experimental(since = "0.1.22")
    Check check() {
        return check;
    }

    /** The checkbox of {@link #withCheck}. */
    @Experimental(since = "0.1.22")
    public static final class Check {
        private final String hint;
        private final BooleanSupplier get;
        private final Consumer<Boolean> set;

        Check(String hint, BooleanSupplier get, Consumer<Boolean> set) {
            this.hint = hint;
            this.get = get;
            this.set = set;
        }

        /**
         * The text shown next to the checkbox when the mouse is over it.
         *
         * @return the hint given to {@link #withCheck}
         */
        String hint() {
            return hint;
        }

        /**
         * Whether the checkbox is checked now.
         *
         * @return the value read from the getter given to {@link #withCheck}
         */
        boolean isOn() {
            return get.getAsBoolean();
        }

        /** Flips the checkbox, through the setter given to {@link #withCheck}. */
        void toggle() {
            set.accept(!get.getAsBoolean());
        }
    }

    /** When the option appears ({@link #visibleWhen}); null = always. */
    private BooleanSupplier visible;

    /**
     * The option only appears while {@code when} is true (the Panel checks it every frame): for a
     * group of options that only makes sense in one mode (those of each piece, in per-piece mode).
     * Returns this option, for chaining.
     */
    @Experimental(since = "0.1.19")
    public Option visibleWhen(BooleanSupplier when) {
        visible = when;
        return this;
    }

    /** Does the option appear now? */
    @Experimental(since = "0.1.19")
    boolean isVisible() {
        return visible == null || visible.getAsBoolean();
    }

    /** The row's key ({@link #withKey}), or null. */
    @Experimental(since = "0.1.19")
    Key key() {
        return key;
    }

    /**
     * Option to choose between values (cycle, color): the Panel shows the back and forward arrows.
     * Actions and texts do not.
     */
    @Experimental(since = "0.1.20")
    boolean isStepped() {
        return false;
    }

    /** The short description under the label ({@link #describe}); null if none. */
    private String description;

    /**
     * A short description, drawn as a dim line under the option's label (wrapped when it does not
     * fit). Without one the row takes its usual height; hidden with the option ({@link
     * #visibleWhen}). Returns this option, for chaining.
     *
     * <pre>
     * page.option(Option.toggle("Invert colors", get, set).describe("Light on dark, dark on light"));
     * </pre>
     *
     * @param text the description, already translated (null or empty: none)
     * @return this option
     */
    @Experimental(since = "0.2.0")
    public Option describe(String text) {
        description = text == null || text.isEmpty() ? null : text;
        return this;
    }

    /** The description ({@link #describe}), or null. */
    String description() {
        return description;
    }

    /** Is it a button that opens a screen ({@link #screen})? */
    boolean isScreen() {
        return false;
    }

    /** Marks this option as advanced and returns it, for chaining at creation. */
    public Option advanced() {
        advanced = true;
        return this;
    }

    /**
     * Whether the option was marked with {@link #advanced}.
     *
     * @return true if the Panel keeps it under "More options"
     */
    boolean isAdvanced() {
        return advanced;
    }

    /** Is it a key row ({@link #keyRow}), whose whole row is the key label? */
    boolean isKeyRow() {
        return false;
    }

    /**
     * Is it a section's "Restore defaults"? The screen draws it with an icon and in another tone.
     */
    boolean isRestore() {
        return false;
    }

    /**
     * The value as shown on the option's button (may carry formatting codes).
     *
     * @return the current value's text
     */
    abstract String value();

    /** Left button: next value; right: previous. */
    abstract void click(boolean forward);

    /**
     * On or off, for those that only have two states; null for the others. The Panel uses it to
     * summarize a closed section ("9 of 14") without needing to know what each option is.
     */
    Boolean state() {
        return null;
    }

    /**
     * The label and the value, as one line ("Label: value").
     *
     * @return the text of the option's button
     */
    String text() {
        return label + ": " + value();
    }

    /** Index (0-15) of a color code ("f", "c"...); unknown = white. */
    private static int colorIndex(String code) {
        int i =
                code == null || code.isEmpty()
                        ? -1
                        : CODES.indexOf(Character.toLowerCase(code.charAt(0)));
        return i < 0 ? CODES.length() - 1 : i;
    }

    /** Formatting prefix (section sign + code) for a colored string. */
    private static String fmt(String code) {
        return "§" + CODES.charAt(colorIndex(code));
    }

    /** Name of the color, in the game's language. */
    private static String colorName(String code) {
        return Lang.tr("steinloader.color." + CODES.charAt(colorIndex(code)));
    }

    /**
     * An on/off button: shows yes or no, a click flips it.
     *
     * @param label the option's text
     * @param get reads the current value
     * @param set stores a new value
     * @return the option
     */
    public static Option toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
        return new Option(label) {
            @Override
            String value() {
                return get.getAsBoolean() ? "§a" + Lang.tr("gui.yes") : "§c" + Lang.tr("gui.no");
            }

            @Override
            Boolean state() {
                return get.getAsBoolean();
            }

            @Override
            void click(boolean forward) {
                set.accept(!get.getAsBoolean());
            }
        };
    }

    /**
     * A button that cycles through {@code names}: left click goes to the next one, right click to
     * the previous one, wrapping around.
     *
     * @param label the option's text
     * @param names the text of each value; the value is its index
     * @param get reads the current index
     * @param set stores a new index
     * @return the option
     */
    public static Option cycle(String label, String[] names, IntSupplier get, IntConsumer set) {
        return new Option(label) {
            @Override
            boolean isStepped() {
                return true;
            }

            @Override
            String value() {
                int i = get.getAsInt();
                return i >= 0 && i < names.length ? names[i] : "?";
            }

            @Override
            void click(boolean forward) {
                int n = names.length;
                set.accept(((get.getAsInt() + (forward ? 1 : -1)) % n + n) % n);
            }
        };
    }

    /**
     * A button that cycles through the 16 game colors (codes 0-9, a-f), showing the color's name in
     * that color.
     *
     * @param label the option's text
     * @param get reads the current code ("f", "c"...)
     * @param set stores a new code
     * @return the option
     */
    public static Option color(String label, Supplier<String> get, Consumer<String> set) {
        return new Option(label) {
            @Override
            boolean isStepped() {
                return true;
            }

            @Override
            String value() {
                return fmt(get.get()) + colorName(get.get());
            }

            @Override
            void click(boolean forward) {
                int i =
                        (colorIndex(get.get()) + (forward ? 1 : CODES.length() - 1))
                                % CODES.length();
                set.accept(String.valueOf(CODES.charAt(i)));
            }
        };
    }

    /**
     * A button that runs {@code run} on every click (either mouse button).
     *
     * @param label the option's text
     * @param value the text shown on the button
     * @param run what the click does
     * @return the option
     */
    public static Option action(String label, String value, Runnable run) {
        return new Option(label) {
            @Override
            String value() {
                return value;
            }

            @Override
            void click(boolean forward) {
                run.run();
            }
        };
    }

    /**
     * A button that runs {@code run} on every click (either mouse button), with the text on its
     * right read live: {@code value} is asked every time the Panel or the HUD editor draws the
     * button, so it can show a state that changes on its own (a countdown, "Running...", the result
     * of the last click).
     *
     * <pre>
     * page.option(Option.action("Sort chest", () -&gt; sorting ? "Sorting..." : "", this::sort));
     * </pre>
     *
     * @param label the option's text
     * @param value the text shown on the button, asked on every draw (keep it cheap; null shows
     *     nothing)
     * @param run what the click does
     * @return the option
     */
    @Experimental(since = "0.2.0")
    public static Option action(String label, Supplier<String> value, Runnable run) {
        if (value == null) {
            throw new IllegalArgumentException("Option.action: the value supplier is null");
        }
        return new Option(label) {
            @Override
            String value() {
                String v = value.get();
                return v == null ? "" : v;
            }

            @Override
            void click(boolean forward) {
                run.run();
            }
        };
    }

    /**
     * A button that opens a screen of the mod, for what is not configuration (an editor used by
     * dragging, a long list): drawn as a row with an arrow, inside the page and section where it is
     * added, like any other option ({@link #visibleWhen}, {@link #advanced} and {@link #describe}
     * work on it). {@link Page#screen} adds one.
     *
     * @param label the row's text
     * @param open receives the screen the player is on (to return to it) and returns the screen to
     *     open (a GuiScreen), or null to stay
     * @return the option
     */
    @Experimental(since = "0.2.0")
    public static Option screen(String label, Function<Object, Object> open) {
        if (open == null) {
            throw new IllegalArgumentException("Option.screen: open is null");
        }
        return new Option(label) {
            @Override
            String value() {
                return "";
            }

            @Override
            boolean isScreen() {
                return true;
            }

            @Override
            void click(boolean forward) {
                Object next = open.apply(Screens.current());
                if (next != null) {
                    Screens.open(next);
                }
            }
        };
    }

    /**
     * "Restore defaults", the same name and the same way everywhere: the first click asks for
     * confirmation ("Confirm?" for 3 seconds) and only the second one runs — returning everything
     * to default by an accidental click would erase what the player took time to choose. Each Panel
     * section has its own, right at its end.
     */
    public static Option restore(Runnable run) {
        return new Option(Lang.tr("steinloader.restore")) {
            private long until;

            @Override
            boolean isRestore() {
                return true;
            }

            @Override
            String value() {
                return System.nanoTime() < until ? "§e" + Lang.tr("steinloader.confirm") : "";
            }

            @Override
            void click(boolean forward) {
                if (System.nanoTime() < until) {
                    until = 0;
                    run.run();
                } else {
                    until = System.nanoTime() + CONFIRM_NANOS;
                }
            }
        };
    }

    /**
     * Number between {@code min} and {@code max}, in steps of {@code step}: a track that is dragged
     * in the Panel. On any screen, left click goes up one step and right click goes down (in the
     * HUD editor, which does not drag).
     *
     * @param format the value's text (e.g. {@code v -> (int) (v * 100) + "%"}); null shows the
     *     number
     */
    @Experimental(since = "0.1.15")
    public static Slider slider(
            String label,
            double min,
            double max,
            double step,
            DoubleSupplier get,
            DoubleConsumer set,
            DoubleFunction<String> format) {
        return new Slider(label, min, max, step, get, set, format);
    }

    /**
     * Choose a key: the click waits for the next key, Esc gives up, right click clears it (0 =
     * none).
     */
    @Experimental(since = "0.1.15")
    public static Key key(String label, IntSupplier get, IntConsumer set) {
        return new Key(label, get, set);
    }

    /**
     * A key binding on a row of its own: the name on the left, the key in the square label on the
     * right (as {@link #withKey} draws it), and the whole row is the button — a click waits for the
     * next key or mouse button (Esc gives up), right click clears it (0 = none). For a list of
     * keys, such as a mod's own key bindings on the Panel.
     *
     * <pre>
     * page.option(Option.keyRow("Zoom", () -&gt; config.zoomKey, k -&gt; config.zoomKey = k));
     * </pre>
     *
     * @param label the row's text
     * @param get reads the key code (0 none; negative, a mouse button: -100 + button)
     * @param set stores the new key code
     * @return the option
     */
    @Experimental(since = "0.2.0")
    public static Option keyRow(String label, IntSupplier get, IntConsumer set) {
        return new Option(label) {
            @Override
            String value() {
                return "";
            }

            @Override
            void click(boolean forward) {
                key().click(forward);
            }

            @Override
            boolean isKeyRow() {
                return true;
            }
        }.withKey(get, set);
    }

    /** A number on a track ({@link #slider}). */
    @Experimental(since = "0.1.15")
    public static final class Slider extends Option {
        /** The smallest value. */
        public final double min;

        /** The largest value (never below {@link #min}). */
        public final double max;

        /** The step the value snaps to; 0 = no step. */
        public final double step;

        private final DoubleSupplier get;
        private final DoubleConsumer set;
        private final DoubleFunction<String> format;

        Slider(
                String label,
                double min,
                double max,
                double step,
                DoubleSupplier get,
                DoubleConsumer set,
                DoubleFunction<String> format) {
            super(label);
            this.min = min;
            this.max = Math.max(min, max);
            this.step = step > 0 ? step : 0;
            this.get = get;
            this.set = set;
            this.format = format;
        }

        /**
         * The current value.
         *
         * @return the value read from the getter given to {@link #slider}
         */
        double get() {
            return get.getAsDouble();
        }

        /** Stores the value clamped to the range and the step. */
        void set(double v) {
            double c = Math.max(min, Math.min(max, v));
            if (step > 0) {
                c = Math.max(min, Math.min(max, min + Math.round((c - min) / step) * step));
            }
            set.accept(c);
        }

        /** Where the value is on the track, from 0 to 1. */
        float fraction() {
            return max == min ? 0 : (float) ((get() - min) / (max - min));
        }

        /** Stores by position on the track (0 to 1): the drag. */
        void setFraction(float f) {
            set(min + Math.max(0, Math.min(1, f)) * (max - min));
        }

        @Override
        String value() {
            double v = get();
            if (format != null) {
                return format.apply(v);
            }
            return v == Math.rint(v) && Math.abs(v) < 1e9
                    ? String.valueOf((long) v)
                    : String.format("%.2f", v);
        }

        @Override
        void click(boolean forward) {
            double by = step > 0 ? step : (max - min) / 20;
            set(get() + (forward ? by : -by));
        }
    }

    /** A key picker ({@link #key(String, IntSupplier, IntConsumer)}). */
    @Experimental(since = "0.1.15")
    public static final class Key extends Option {
        private final IntSupplier get;
        private final IntConsumer set;
        private boolean listening;

        Key(String label, IntSupplier get, IntConsumer set) {
            super(label);
            this.get = get;
            this.set = set;
        }

        /** Waiting for the key? The screen sends the next one to {@link #keyPressed}. */
        boolean isListening() {
            return listening;
        }

        /**
         * The key that arrived while waiting. Esc gives up without changing anything.
         *
         * @return true if the key was used here (the screen does nothing more with it)
         */
        boolean keyPressed(int keyCode) {
            if (!listening) {
                return false;
            }
            listening = false;
            if (keyCode != Keys.KEY_ESCAPE) {
                set.accept(keyCode);
            }
            return true;
        }

        /**
         * A mouse button while waiting (0 left, 1 right, 2 middle, 3 and 4 the side ones): becomes
         * the key, with the game's mouse code (-100 + button). The left one only gives up (it is
         * the one that clicks in the Panel).
         *
         * @return true if the click was used here
         */
        @Experimental(since = "0.1.22")
        boolean mousePressed(int button) {
            if (!listening) {
                return false;
            }
            listening = false;
            if (button > 0) {
                set.accept(button - MOUSE_KEY_OFFSET);
            }
            return true;
        }

        /** The key code (0 none; negative, mouse button: -100 + button). */
        @Experimental(since = "0.1.22")
        int code() {
            return get.getAsInt();
        }

        @Override
        String value() {
            if (listening) {
                return "§e> " + Lang.tr("steinloader.key.press") + " <";
            }
            int code = get.getAsInt();
            if (code < 0) {
                return Lang.tr("steinloader.key.mouse", code + MOUSE_KEY_OFFSET + 1);
            }
            return code == 0 ? "§7" + Lang.tr("steinloader.key.none") : Host.INSTANCE.keyName(code);
        }

        @Override
        void click(boolean forward) {
            if (forward) {
                listening = !listening;
            } else {
                listening = false;
                set.accept(0);
            }
        }
    }

    /** Free text (e.g. a list of colors): a text field, not a button. One per element. */
    public static final class Text extends Option {
        /** Reads the current text. */
        public final Supplier<String> get;

        /** Stores the text the player typed. */
        public final Consumer<String> set;

        /** Gray text shown while the field is empty. */
        public final String hint;

        /** Password: the screen shows dots in place of the letters. */
        public final boolean secret;

        /**
         * A text field.
         *
         * @param label the option's text
         * @param hint gray text shown while the field is empty
         * @param get reads the current text
         * @param set stores the text the player typed
         */
        public Text(String label, String hint, Supplier<String> get, Consumer<String> set) {
            this(label, hint, get, set, false);
        }

        /**
         * A text field, optionally a password field.
         *
         * @param label the option's text
         * @param hint gray text shown while the field is empty
         * @param get reads the current text
         * @param set stores the text the player typed
         * @param secret true to show dots in place of the letters
         */
        public Text(
                String label,
                String hint,
                Supplier<String> get,
                Consumer<String> set,
                boolean secret) {
            super(label);
            this.hint = hint;
            this.get = get;
            this.set = set;
            this.secret = secret;
        }

        @Override
        String value() {
            return get.get();
        }

        @Override
        void click(boolean forward) {}
    }
}
