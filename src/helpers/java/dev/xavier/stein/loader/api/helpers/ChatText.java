/*
 * SPDX-License-Identifier: MIT
 * Copyright (c) 2026 Breno Xavier
 *
 * Part of the Stein Loader API, licensed under the MIT License (see LICENSE-API).
 */

package dev.xavier.stein.loader.api.helpers;

import dev.xavier.stein.loader.api.Experimental;
import dev.xavier.stein.loader.api.Log;

import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;

import java.util.Locale;

/**
 * The game's text components (IChatComponent) as plain values: make one, read its text with or
 * without the color codes, join two, keep one as JSON, and read what clicking it does. Components
 * are passed as Object, as the rest of the chat API passes them.
 *
 * <p>Built only on the game's own classes. Any thread.
 */
@Experimental(since = "0.2.0")
public final class ChatText {

    private ChatText() {}

    /**
     * A game text component with that text.
     *
     * @param text the text (null is "")
     * @return the component (ChatComponentText)
     */
    public static Object text(String text) {
        return new ChatComponentText(text == null ? "" : text);
    }

    /**
     * A component's text, without the color codes; "" if it is not a component.
     *
     * @param component the component
     * @return the text
     */
    public static String plain(Object component) {
        // getUnformattedText only strips the styles' formatting: the "§a" written inside the text
        // stay, and are stripped here.
        return component instanceof IChatComponent c
                ? EnumChatFormatting.getTextWithoutFormattingCodes(c.getUnformattedText())
                : "";
    }

    /**
     * A component's text with the color codes; "" if it is not a component.
     *
     * @param component the component
     * @return the text
     */
    public static String formatted(Object component) {
        if (!(component instanceof IChatComponent c)) {
            return "";
        }
        // A plain text without siblings (what mods build, and the game's names): the same String
        // the game's getFormattedText gives, without the iterator, the array and the builder it
        // allocates (a mod that paints every name every frame calls this a lot).
        if (c.getClass() == ChatComponentText.class && c.getSiblings().isEmpty()) {
            return c.getChatStyle().getFormattingCode()
                    + c.getUnformattedTextForChat()
                    + EnumChatFormatting.RESET;
        }
        return c.getFormattedText();
    }

    /**
     * A new component: a copy of {@code component} followed by {@code tail} (each keeps its own
     * colors and click events). Either may be a String, taken as {@link #text}.
     *
     * @param component the head
     * @param tail what follows it
     * @return the new component
     */
    public static Object append(Object component, Object tail) {
        IChatComponent head = component(component);
        IChatComponent rest = component(tail);
        if (head == null) {
            return rest == null ? new ChatComponentText("") : rest.createCopy();
        }
        // A parent with no text and no style keeps the two from sharing styles: the tail must not
        // inherit the head's color, nor the head's click.
        IChatComponent out = new ChatComponentText("");
        out.appendSibling(head.createCopy());
        if (rest != null) {
            out.appendSibling(rest.createCopy());
        }
        return out;
    }

    /**
     * A component as the game's JSON (colors, click and hover events kept); "" if none.
     *
     * @param component the component
     * @return the JSON
     */
    public static String toJson(Object component) {
        return component instanceof IChatComponent c
                ? IChatComponent.Serializer.componentToJson(c)
                : "";
    }

    /**
     * A component from {@link #toJson}; null if the text is not one.
     *
     * @param json the JSON
     * @return the component, or null
     */
    public static Object fromJson(String json) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return IChatComponent.Serializer.jsonToComponent(json);
        } catch (RuntimeException e) {
            Log.of("chat").info("not a chat component: " + e);
            return null;
        }
    }

    /**
     * What clicking a text does: "open_url", "open_file", "run_command", "suggest_command",
     * "change_page", or "" if nothing.
     *
     * @param component the text
     * @return the action
     */
    public static String clickAction(Object component) {
        ClickEvent e = click(component);
        return e == null || e.getAction() == null
                ? ""
                : e.getAction().getCanonicalName().toLowerCase(Locale.ROOT);
    }

    /**
     * The address or command of a text's click ({@link #clickAction}), "" if none.
     *
     * @param component the text
     * @return the value
     */
    public static String clickValue(Object component) {
        ClickEvent e = click(component);
        return e == null || e.getValue() == null ? "" : e.getValue();
    }

    private static ClickEvent click(Object component) {
        if (!(component instanceof IChatComponent c)) {
            return null;
        }
        ChatStyle style = c.getChatStyle();
        return style == null ? null : style.getChatClickEvent();
    }

    private static IChatComponent component(Object o) {
        if (o instanceof IChatComponent c) {
            return c;
        }
        return o == null ? null : new ChatComponentText(o.toString());
    }
}
