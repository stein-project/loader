/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.mixin;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Reads a mod's mixins from its jar before Mixin sees them, to refuse what can never work with a
 * clear reason: a mixin into Stein's own classes (D11) or into a method the Bridge rewrote (D10).
 * It also keeps what the failure guard needs later: each configuration's package and each mixin's
 * refmap entries.
 */
final class MixinScan {

    private static final String MIXIN = "Lorg/spongepowered/asm/mixin/Mixin;";
    private static final String OVERWRITE = "Lorg/spongepowered/asm/mixin/Overwrite;";
    private static final String AT = "Lorg/spongepowered/asm/mixin/injection/At;";

    /** A configuration as read from the jar. */
    record Config(
            String file,
            String pkg,
            List<String> mixins,
            Map<String, Map<String, String>> refmap) {}

    /** What was found: the configurations, or why the mod is refused (key and arguments). */
    static final class Result {
        final List<Config> configs = new ArrayList<>();

        /** The game classes the mixins target (internal names). */
        final List<String> classTargets = new ArrayList<>();

        String failureKey;
        Object[] failureArgs = new Object[0];

        void fail(String key, Object... args) {
            if (failureKey == null) {
                failureKey = key;
                failureArgs = args;
            }
        }
    }

    private MixinScan() {}

    static Result scan(URL jar, List<String> configFiles, RewrittenTargets table) {
        Result r = new Result();
        try (ZipFile z = new ZipFile(new File(jar.toURI()))) {
            for (String file : configFiles) {
                Config c = config(z, file, r);
                if (c == null) {
                    return r;
                }
                r.configs.add(c);
                if (!packageAlone(z, c, r)) {
                    return r;
                }
                for (String mixin : c.mixins()) {
                    checkMixin(z, c, mixin, table, r);
                    if (r.failureKey != null) {
                        return r;
                    }
                }
            }
        } catch (IOException | URISyntaxException | RuntimeException | StackOverflowError e) {
            r.fail("steinloader.fail.mixinConfig", String.valueOf(configFiles), e.toString());
        }
        return r;
    }

    /**
     * A mixin package holds only the mixins (and their nested classes): Mixin refuses to load any
     * other class of it, and two configurations sharing a package would claim each other's classes.
     */
    private static boolean packageAlone(ZipFile z, Config c, Result r) {
        String dir = c.pkg().replace('.', '/') + "/";
        for (Config other : r.configs) {
            if (other != c && (other.pkg() + ".").startsWith(c.pkg() + ".")
                    || other != c && (c.pkg() + ".").startsWith(other.pkg() + ".")) {
                r.fail(
                        "steinloader.fail.mixinConfig",
                        c.file(),
                        "its package overlaps the one of " + other.file());
                return false;
            }
        }
        java.util.Set<String> mixins = new java.util.HashSet<>();
        for (String mixin : c.mixins()) {
            mixins.add(dir + mixin.replace('.', '/'));
        }
        for (java.util.Enumeration<? extends ZipEntry> en = z.entries(); en.hasMoreElements(); ) {
            String n = en.nextElement().getName();
            if (!n.startsWith(dir) || !n.endsWith(".class")) {
                continue;
            }
            String cls = n.substring(0, n.length() - ".class".length());
            int nested = cls.indexOf('$');
            String outer = nested < 0 ? cls : cls.substring(0, nested);
            if (!mixins.contains(outer) && !cls.endsWith("package-info")) {
                r.fail(
                        "steinloader.fail.mixinConfig",
                        c.file(),
                        cls.replace('/', '.') + " is in the mixin package but is not a mixin");
                return false;
            }
        }
        return true;
    }

    private static Config config(ZipFile z, String file, Result r) throws IOException {
        Map<?, ?> o = jsonObject(z, file);
        if (o == null) {
            r.fail("steinloader.fail.mixinConfig", file, "not found in the mod");
            return null;
        }
        String pkg = Json.text(o, "package", "");
        if (pkg.isEmpty()) {
            r.fail("steinloader.fail.mixinConfig", file, "no \"package\"");
            return null;
        }
        List<String> mixins = new ArrayList<>(Json.strings(o, "mixins"));
        mixins.addAll(Json.strings(o, "client"));
        Map<String, Map<String, String>> refmap = new HashMap<>();
        String refmapFile = Json.text(o, "refmap", "");
        if (!refmapFile.isEmpty()) {
            Map<?, ?> rm = jsonObject(z, refmapFile);
            if (rm != null && rm.get("mappings") instanceof Map<?, ?> mappings) {
                for (Map.Entry<?, ?> e : mappings.entrySet()) {
                    if (e.getValue() instanceof Map<?, ?> entries) {
                        Map<String, String> m = new HashMap<>();
                        for (Map.Entry<?, ?> x : entries.entrySet()) {
                            if (x.getValue() instanceof String s) {
                                m.put(String.valueOf(x.getKey()), s);
                            }
                        }
                        refmap.put(String.valueOf(e.getKey()), m);
                    }
                }
            }
        }
        return new Config(file, pkg, mixins, refmap);
    }

    private static Map<?, ?> jsonObject(ZipFile z, String file) throws IOException {
        ZipEntry e = z.getEntry(file);
        if (e == null) {
            return null;
        }
        try (InputStream in = z.getInputStream(e)) {
            return Json.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8))
                            instanceof Map<?, ?> m
                    ? m
                    : null;
        }
    }

    private static void checkMixin(
            ZipFile z, Config c, String mixin, RewrittenTargets table, Result r)
            throws IOException {
        String internal = (c.pkg() + "." + mixin).replace('.', '/');
        ZipEntry e = z.getEntry(internal + ".class");
        if (e == null) {
            r.fail("steinloader.fail.mixinConfig", c.file(), "no class " + internal);
            return;
        }
        ClassNode node = new ClassNode();
        try (InputStream in = z.getInputStream(e)) {
            new ClassReader(in.readAllBytes()).accept(node, ClassReader.SKIP_CODE);
        }
        Map<String, String> refs = c.refmap().getOrDefault(internal, Map.of());
        List<String> targets = targets(node, refs);
        r.classTargets.addAll(targets);
        for (String t : targets) {
            if (t.startsWith("dev/xavier/stein/")) {
                r.fail("steinloader.fail.steinTarget", simple(internal), t.replace('/', '.'));
                return;
            }
        }
        for (MethodNode m : node.methods) {
            for (AnnotationNode a : annotations(m)) {
                if (OVERWRITE.equals(a.desc)) {
                    injectInto(table, new Selector(null, m.name, m.desc), targets, internal, r);
                } else if (isInjector(a.desc)) {
                    checkInjector(table, a, refs, targets, internal, r);
                }
                if (r.failureKey != null) {
                    return;
                }
            }
        }
    }

    /** The methods an injector goes into, and the calls its injection points name. */
    private static void checkInjector(
            RewrittenTargets table,
            AnnotationNode a,
            Map<String, String> refs,
            List<String> targets,
            String mixin,
            Result r) {
        List<Selector> into = new ArrayList<>();
        for (String sel : methods(a)) {
            Selector s = Selector.parse(refs.getOrDefault(sel, sel));
            if (s != null) {
                into.add(s);
                injectInto(table, s, targets, mixin, r);
            }
        }
        for (String sel : atTargets(a)) {
            String mapped = refs.getOrDefault(sel, sel);
            if (mapped.startsWith("Lorg/lwjgl/") || mapped.startsWith("org/lwjgl/")) {
                // D20: OpenGL and the window belong to Stein GFX
                r.fail("steinloader.fail.rewritten.lwjgl", simple(mixin), mapped);
                return;
            }
            Selector call = Selector.parse(mapped);
            if (call == null || call.owner == null) {
                continue;
            }
            for (RewrittenTargets.Target t :
                    table.find(call.owner, call.name, call.desc, targets)) {
                if (!"redirect".equals(t.kind())) {
                    warn(mixin, t);
                } else if (t.global() || callInside(t, into, targets)) {
                    fail(t, mixin, r);
                    return;
                }
            }
        }
    }

    /** Is one of the methods the injector goes into among those where the redirect applies? */
    private static boolean callInside(
            RewrittenTargets.Target t, List<Selector> into, List<String> targets) {
        for (Selector s : into) {
            if (s.owner != null) {
                if (t.appliesIn(s.owner, s.name, s.desc)) {
                    return true;
                }
            } else {
                for (String owner : targets) {
                    if (t.appliesIn(owner, s.name, s.desc)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Injecting into a rewritten method: refused when Stein GFX draws it or the table says so; a
     * replaced body only warns (HEAD and RETURN injections still apply). A call redirected only
     * inside some methods does not concern the method itself: the game still calls it elsewhere.
     */
    private static void injectInto(
            RewrittenTargets table, Selector s, List<String> targets, String mixin, Result r) {
        for (RewrittenTargets.Target t : table.find(s.owner, s.name, s.desc, targets)) {
            if ("redirect".equals(t.kind()) && !t.global()) {
                continue;
            }
            boolean error = "gfx".equals(t.kind()) || ("redirect".equals(t.kind()) && t.error());
            if (error) {
                fail(t, mixin, r);
                return;
            }
            warn(mixin, t);
        }
    }

    private static void fail(RewrittenTargets.Target t, String mixin, Result r) {
        r.fail("steinloader.fail.rewritten." + t.kind(), simple(mixin), what(t), t.use());
    }

    private static void warn(String mixin, RewrittenTargets.Target t) {
        System.out.println(
                "[loader] warning: mixin "
                        + simple(mixin)
                        + " touches "
                        + what(t)
                        + ", which the Bridge rewrote ("
                        + t.kind()
                        + "): only HEAD and RETURN injections are sure to apply. "
                        + t.use());
    }

    private static String what(RewrittenTargets.Target t) {
        return t.mcp().isEmpty() ? t.owner() + "." + t.name() + t.desc() : t.mcp();
    }

    static boolean isInjector(String desc) {
        return desc.startsWith("Lorg/spongepowered/asm/mixin/injection/")
                        && !desc.startsWith("Lorg/spongepowered/asm/mixin/injection/At")
                        && !desc.equals("Lorg/spongepowered/asm/mixin/injection/Desc;")
                        && !desc.equals("Lorg/spongepowered/asm/mixin/injection/Coerce;")
                || desc.startsWith("Lcom/llamalad7/mixinextras/injector/");
    }

    /** The {@code method} values of an injector annotation. */
    static List<String> methods(AnnotationNode a) {
        List<String> out = new ArrayList<>();
        collect(a, out, false, false);
        return out;
    }

    /** Every {@code @At(target)} of an injector annotation (slices included). */
    static List<String> atTargets(AnnotationNode a) {
        List<String> out = new ArrayList<>();
        collect(a, out, true, false);
        return out;
    }

    private static void collect(AnnotationNode a, List<String> out, boolean wantAt, boolean inAt) {
        if (a.values == null) {
            return;
        }
        for (int k = 0; k + 1 < a.values.size(); k += 2) {
            String key = (String) a.values.get(k);
            Object v = a.values.get(k + 1);
            boolean take = wantAt ? inAt && "target".equals(key) : !inAt && "method".equals(key);
            if (take) {
                if (v instanceof String s) {
                    out.add(s);
                } else if (v instanceof List<?> l) {
                    for (Object x : l) {
                        if (x instanceof String s) {
                            out.add(s);
                        }
                    }
                }
            } else if (v instanceof AnnotationNode n) {
                collect(n, out, wantAt, AT.equals(n.desc));
            } else if (v instanceof List<?> l) {
                for (Object x : l) {
                    if (x instanceof AnnotationNode n) {
                        collect(n, out, wantAt, AT.equals(n.desc));
                    }
                }
            }
        }
    }

    /** The classes named by {@code @Mixin} (internal names), through the refmap for strings. */
    static List<String> targets(ClassNode node, Map<String, String> refs) {
        List<String> out = new ArrayList<>();
        for (AnnotationNode a : annotations(node)) {
            if (!MIXIN.equals(a.desc) || a.values == null) {
                continue;
            }
            for (int k = 0; k + 1 < a.values.size(); k += 2) {
                String key = (String) a.values.get(k);
                if (!(a.values.get(k + 1) instanceof List<?> l)) {
                    continue;
                }
                for (Object x : l) {
                    if ("value".equals(key) && x instanceof Type t) {
                        out.add(t.getInternalName());
                    } else if ("targets".equals(key) && x instanceof String s) {
                        out.add(refs.getOrDefault(s, s).replace('.', '/'));
                    }
                }
            }
        }
        return out;
    }

    static List<AnnotationNode> annotations(ClassNode c) {
        List<AnnotationNode> out = new ArrayList<>();
        if (c.visibleAnnotations != null) {
            out.addAll(c.visibleAnnotations);
        }
        if (c.invisibleAnnotations != null) {
            out.addAll(c.invisibleAnnotations);
        }
        return out;
    }

    static List<AnnotationNode> annotations(MethodNode m) {
        List<AnnotationNode> out = new ArrayList<>();
        if (m.visibleAnnotations != null) {
            out.addAll(m.visibleAnnotations);
        }
        if (m.invisibleAnnotations != null) {
            out.addAll(m.invisibleAnnotations);
        }
        return out;
    }

    private static String simple(String internal) {
        return internal.substring(internal.lastIndexOf('/') + 1);
    }

    /** A target selector: {@code Lowner;name(desc)}, {@code name(desc)} or {@code name}. */
    record Selector(String owner, String name, String desc) {

        /** A method selector; null for a field or a pattern. */
        static Selector parse(String s) {
            Redirected m = member(s);
            return m == null || m.field() ? null : new Selector(m.owner(), m.name(), m.desc());
        }
    }

    /**
     * What a {@code @Redirect} replaced: a method call, a field access ({@code field}) or, for
     * {@code NEW}, a constructor (name {@code <init>}). {@code desc} may be null (not named).
     */
    record Redirected(String owner, String name, String desc, boolean field) {}

    /** {@code Lowner;name(desc)}, {@code Lowner;name:desc}, {@code name}...; null for patterns. */
    static Redirected member(String s) {
        String rest = s.trim();
        String owner = null;
        int paren = rest.indexOf('(');
        int semi = rest.indexOf(';');
        if (rest.startsWith("L") && semi > 0 && (paren < 0 || semi < paren)) {
            owner = rest.substring(1, semi);
            rest = rest.substring(semi + 1);
        } else {
            int dot = rest.lastIndexOf('.', paren < 0 ? rest.length() : paren);
            if (dot > 0) {
                owner = rest.substring(0, dot).replace('.', '/');
                rest = rest.substring(dot + 1);
            }
        }
        int colon = rest.indexOf(':');
        if (colon >= 0) {
            String name = rest.substring(0, colon);
            String desc = rest.substring(colon + 1);
            return name.isEmpty()
                    ? null
                    : new Redirected(owner, name, desc.isEmpty() ? null : desc, true);
        }
        paren = rest.indexOf('(');
        String name = paren < 0 ? rest : rest.substring(0, paren);
        String desc = paren < 0 ? null : rest.substring(paren);
        if (name.isEmpty() || name.startsWith("/") || name.endsWith("*")) {
            return null; // patterns are not checked
        }
        return new Redirected(owner, name, desc, false);
    }

    /**
     * What a {@code @Redirect} annotation replaced: its own {@code at} only (not the {@code slice}
     * boundaries), through the refmap; null when unknown.
     */
    static Redirected redirected(AnnotationNode redirect, Map<String, String> refs) {
        AnnotationNode at = null;
        if (redirect.values != null) {
            for (int k = 0; k + 1 < redirect.values.size(); k += 2) {
                if (!"at".equals(redirect.values.get(k))) {
                    continue;
                }
                // a single @At, or an array of one (as the annotation is declared)
                Object v = redirect.values.get(k + 1);
                if (v instanceof AnnotationNode a) {
                    at = a;
                } else if (v instanceof List<?> l
                        && !l.isEmpty()
                        && l.get(0) instanceof AnnotationNode a) {
                    at = a;
                }
            }
        }
        if (at == null || at.values == null) {
            return null;
        }
        String value = null;
        String target = null;
        for (int k = 0; k + 1 < at.values.size(); k += 2) {
            Object v = at.values.get(k + 1);
            if ("value".equals(at.values.get(k)) && v instanceof String str) {
                value = str;
            } else if ("target".equals(at.values.get(k)) && v instanceof String str) {
                target = str;
            }
        }
        if (target == null) {
            return null;
        }
        String mapped = refs.getOrDefault(target, target);
        if ("NEW".equals(value)) {
            // "Lowner;", "owner" or "Lowner;<init>(...)V"
            String owner = mapped;
            String desc = null;
            int init = mapped.indexOf("<init>");
            if (init >= 0) {
                owner = mapped.substring(0, init);
                desc = mapped.substring(init + "<init>".length());
            }
            if (owner.startsWith("L") && owner.endsWith(";")) {
                owner = owner.substring(1, owner.length() - 1);
            }
            owner = owner.replace('.', '/');
            return owner.isEmpty() ? null : new Redirected(owner, "<init>", desc, false);
        }
        Redirected m = member(mapped);
        return m == null || m.owner() == null ? null : m;
    }
}
