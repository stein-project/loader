/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.mixin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The game methods the Bridge rewrote (D10), from {@code steinbridge/rewritten-targets.json} in the
 * Bridge jar: a mixin that targets one of them would not find what it looks for (the body is the
 * Bridge's, the call was redirected everywhere, or Stein GFX draws it), so the Loader refuses it
 * with the alternative the table gives.
 *
 * <p>Each entry: {@code {"owner", "name", "desc"}} (obfuscated), {@code "mcp"} (readable), {@code
 * "kind"} ({@code gfx}: Stein GFX draws it; {@code body}: the Bridge replaced the body; {@code
 * redirect}: calls to it were redirected), {@code "severity"} ({@code error|warn}), {@code "use"}
 * (the alternative), and for a redirect that applies only inside some methods {@code "in"} ({@code
 * "owner.name(desc)"}, or {@code "owner.name"} for every overload).
 */
final class RewrittenTargets {

    static final String RESOURCE = "steinbridge/rewritten-targets.json";

    /** One rewritten method. */
    record Target(
            String owner,
            String name,
            String desc,
            String mcp,
            String kind,
            String severity,
            String use,
            List<String> in) {

        boolean error() {
            return !"warn".equals(severity);
        }

        /** A redirect that applies everywhere (no {@code "in"} list). */
        boolean global() {
            return in.isEmpty();
        }

        /**
         * Does the redirect apply inside this method ({@code owner}, {@code name}, {@code desc})?
         */
        boolean appliesIn(String owner, String name, String desc) {
            for (String m : in) {
                int dot = m.indexOf('.');
                int paren = m.indexOf('(');
                String o = m.substring(0, dot);
                String n = paren < 0 ? m.substring(dot + 1) : m.substring(dot + 1, paren);
                String d = paren < 0 ? null : m.substring(paren);
                if (o.equals(owner)
                        && n.equals(name)
                        && (d == null || desc == null || d.equals(desc))) {
                    return true;
                }
            }
            return false;
        }
    }

    /** Entries by method name: a selector always has the name, not always the owner. */
    private final Map<String, List<Target>> byName;

    private final int size;

    private RewrittenTargets(Map<String, List<Target>> byName, int size) {
        this.byName = byName;
        this.size = size;
    }

    static RewrittenTargets empty() {
        return new RewrittenTargets(Collections.emptyMap(), 0);
    }

    /** Reads the table from the class path; an empty table when there is none. */
    static RewrittenTargets read(ClassLoader cl) {
        try (InputStream in = cl.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                System.out.println(
                        "[loader] no "
                                + RESOURCE
                                + " in the Bridge: no check of rewritten targets");
                return empty();
            }
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            System.out.println("[loader] " + RESOURCE + " unreadable: " + e);
            return empty();
        }
    }

    static RewrittenTargets parse(String text) {
        Object root = Json.parse(text);
        List<?> list =
                root instanceof List<?> l
                        ? l
                        : root instanceof Map<?, ?> m && m.get("targets") instanceof List<?> t
                                ? t
                                : List.of();
        Map<String, List<Target>> byName = new HashMap<>();
        int n = 0;
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> e)) {
                continue;
            }
            Target t =
                    new Target(
                            Json.text(e, "owner", ""),
                            Json.text(e, "name", ""),
                            Json.text(e, "desc", ""),
                            Json.text(e, "mcp", ""),
                            Json.text(e, "kind", "body"),
                            Json.text(e, "severity", "error"),
                            Json.text(e, "use", ""),
                            Json.strings(e, "in"));
            if (!t.owner().isEmpty() && !t.name().isEmpty()) {
                byName.computeIfAbsent(t.name(), k -> new ArrayList<>()).add(t);
                n++;
            }
        }
        return new RewrittenTargets(byName, n);
    }

    int size() {
        return size;
    }

    /**
     * The rewritten methods a selector points to (empty if none).
     *
     * @param owner the owner the selector names (internal name), or null to try each of {@code
     *     classes}
     * @param name the method name
     * @param desc the descriptor the selector names, or null for any
     * @param classes the mixin's target classes (internal names)
     */
    List<Target> find(String owner, String name, String desc, List<String> classes) {
        List<Target> list = byName.get(name);
        if (list == null) {
            return List.of();
        }
        List<Target> out = new ArrayList<>(1);
        for (Target t : list) {
            boolean ownerOk = owner != null ? owner.equals(t.owner()) : classes.contains(t.owner());
            boolean descOk =
                    desc == null || desc.isEmpty() || t.desc().isEmpty() || desc.equals(t.desc());
            if (ownerOk && descOk) {
                out.add(t);
            }
        }
        return out;
    }
}
