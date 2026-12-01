/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.mixin;

import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

/**
 * The launch's checks of mods' mixins (MixinScan), without the game: a mixin into Stein's classes
 * (D11), into a method Stein GFX draws, through a call the Bridge redirects everywhere or only in
 * some methods (D10), into OpenGL (D20), and what passes. Exits 0 when all is well, 1 on failure.
 */
public final class MixinScanTest {

    private static int failures;

    private static final String INJECT = "Lorg/spongepowered/asm/mixin/injection/Inject;";
    private static final String REDIRECT = "Lorg/spongepowered/asm/mixin/injection/Redirect;";

    private static final RewrittenTargets TABLE =
            RewrittenTargets.parse(
                    "[{\"owner\":\"beb\",\"name\":\"a\",\"desc\":\"(Lbfd;Lpk;FFFFFF)V\","
                            + "\"mcp\":\"EntityFX.renderParticle\",\"kind\":\"gfx\","
                            + "\"severity\":\"error\",\"use\":\"use ParticleDraw\"},"
                            + "{\"owner\":\"bfl\",\"name\":\"E\",\"desc\":\"()V\","
                            + "\"mcp\":\"GlStateManager.pushMatrix\",\"kind\":\"redirect\","
                            + "\"severity\":\"warn\",\"use\":\"use WorldRender\"},"
                            + "{\"owner\":\"pr\",\"name\":\"ax\",\"desc\":\"()Z\","
                            + "\"mcp\":\"EntityLivingBase.isInvisible\",\"kind\":\"redirect\","
                            + "\"severity\":\"error\",\"use\":\"use EntityAppearance\","
                            + "\"in\":[\"bjl.a(Lpr;FFFFFF)V\"]},"
                            + "{\"owner\":\"avo\",\"name\":\"c\",\"desc\":\"()V\","
                            + "\"mcp\":\"GuiIngame.x\",\"kind\":\"body\",\"severity\":\"warn\","
                            + "\"use\":\"\"}]");

    public static void main(String[] args) throws IOException {
        File dir = Files.createTempDirectory("mixinscan").toFile();
        check("ok", null, scan(dir, "avo", inject("b()Z", null)));
        check(
                "stein class",
                "steinloader.fail.steinTarget",
                scan(dir, "dev/xavier/stein/bridge/X", inject("b()Z", null)));
        check(
                "gfx method",
                "steinloader.fail.rewritten.gfx",
                scan(dir, "beb", inject("Lbeb;a(Lbfd;Lpk;FFFFFF)V", null)));
        check("body only warns", null, scan(dir, "avo", inject("c()V", null)));
        check(
                "global redirect call",
                "steinloader.fail.rewritten.redirect",
                scan(dir, "avo", redirect("a(F)V", "Lbfl;E()V")));
        check("redirect warn: inject into it passes", null, scan(dir, "bfl", inject("E()V", null)));
        check(
                "local redirect, inside",
                "steinloader.fail.rewritten.redirect",
                scan(dir, "bjl", redirect("a(Lpr;FFFFFF)V", "Lpr;ax()Z")));
        check("local redirect, elsewhere", null, scan(dir, "bjl", redirect("b()V", "Lpr;ax()Z")));
        check(
                "local redirect: inject into it passes",
                null,
                scan(dir, "pr", inject("ax()Z", null)));
        check(
                "lwjgl call",
                "steinloader.fail.rewritten.lwjgl",
                scan(dir, "avo", redirect("a(F)V", "Lorg/lwjgl/opengl/GL11;glEnable(I)V")));
        check(
                "refmap is applied",
                "steinloader.fail.rewritten.gfx",
                scan(dir, "beb", inject("renderParticle", "Lbeb;a(Lbfd;Lpk;FFFFFF)V")));
        // the configuration files themselves
        byte[] mixin = mixinClass("avo", inject("b()Z", null));
        check(
                "lenient JSON: BOM, comments, trailing commas",
                null,
                scanJar(
                        dir,
                        java.util.Map.of(
                                "t.mixins.json",
                                "\uFEFF{ // a comment\n \"package\": \"t.mixin\", /* more */"
                                        + " \"mixins\": [\"M\",], }",
                                "t/mixin/M.class",
                                mixin),
                        List.of("t.mixins.json")));
        check(
                "deep JSON is refused, not a crash",
                "steinloader.fail.mixinConfig",
                scanJar(
                        dir,
                        java.util.Map.of(
                                "t.mixins.json", "[".repeat(100_000), "t/mixin/M.class", mixin),
                        List.of("t.mixins.json")));
        check(
                "a non-mixin class in the mixin package",
                "steinloader.fail.mixinConfig",
                scanJar(
                        dir,
                        java.util.Map.of(
                                "t.mixins.json", "{\"package\":\"t.mixin\",\"mixins\":[\"M\"]}",
                                "t/mixin/M.class", mixin,
                                "t/mixin/Helper.class", mixin),
                        List.of("t.mixins.json")));
        check(
                "nested classes of a mixin are fine",
                null,
                scanJar(
                        dir,
                        java.util.Map.of(
                                "t.mixins.json", "{\"package\":\"t.mixin\",\"mixins\":[\"M\"]}",
                                "t/mixin/M.class", mixin,
                                "t/mixin/M$1.class", mixin),
                        List.of("t.mixins.json")));
        check(
                "two configurations with overlapping packages",
                "steinloader.fail.mixinConfig",
                scanJar(
                        dir,
                        java.util.Map.of(
                                "a.mixins.json",
                                "{\"package\":\"t.mixin\",\"mixins\":[\"M\"]}",
                                "b.mixins.json",
                                "{\"package\":\"t.mixin.sub\",\"mixins\":[\"N\"]}",
                                "t/mixin/M.class",
                                mixin,
                                "t/mixin/sub/N.class",
                                mixin),
                        List.of("a.mixins.json", "b.mixins.json")));
        checkRedirected();
        System.out.println(
                failures == 0 ? "MixinScan: rules ok" : "MixinScan: " + failures + " failure(s)");
        System.exit(failures == 0 ? 0 : 1);
    }

    /** An injector annotation to put on the mixin's one method. */
    private record Ann(String desc, String method, String at, String refmapKey, String mapped) {}

    private static Ann inject(String method, String mapped) {
        return new Ann(INJECT, method, null, method, mapped);
    }

    private static Ann redirect(String method, String target) {
        return new Ann(REDIRECT, method, target, null, null);
    }

    private static MixinScan.Result scan(File dir, String target, Ann ann) throws IOException {
        File jar = new File(dir, "m" + System.nanoTime() + ".jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar.toPath()))) {
            put(
                    out,
                    "t.mixins.json",
                    "{\"package\":\"t.mixin\",\"refmap\":\"t.refmap.json\",\"mixins\":[\"M\"]}");
            String refmap =
                    ann.mapped() == null
                            ? "{\"mappings\":{}}"
                            : "{\"mappings\":{\"t/mixin/M\":{\""
                                    + ann.refmapKey()
                                    + "\":\""
                                    + ann.mapped()
                                    + "\"}}}";
            put(out, "t.refmap.json", refmap);
            out.putNextEntry(new JarEntry("t/mixin/M.class"));
            out.write(mixinClass(target, ann));
            out.closeEntry();
        }
        return MixinScan.scan(jar.toURI().toURL(), List.of("t.mixins.json"), TABLE);
    }

    private static MixinScan.Result scanJar(
            File dir, java.util.Map<String, Object> entries, List<String> configs)
            throws IOException {
        File jar = new File(dir, "j" + System.nanoTime() + ".jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar.toPath()))) {
            for (java.util.Map.Entry<String, Object> e : entries.entrySet()) {
                out.putNextEntry(new JarEntry(e.getKey()));
                out.write(
                        e.getValue() instanceof byte[] b
                                ? b
                                : String.valueOf(e.getValue()).getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        return MixinScan.scan(jar.toURI().toURL(), configs, TABLE);
    }

    /** A {@code @Redirect}'s own {@code at}: method, field and {@code NEW} targets, not slices. */
    private static void checkRedirected() {
        org.objectweb.asm.tree.AnnotationNode redirect =
                new org.objectweb.asm.tree.AnnotationNode(REDIRECT);
        org.objectweb.asm.tree.AnnotationNode slice =
                new org.objectweb.asm.tree.AnnotationNode(
                        "Lorg/spongepowered/asm/mixin/injection/Slice;");
        org.objectweb.asm.tree.AnnotationNode from =
                new org.objectweb.asm.tree.AnnotationNode(
                        "Lorg/spongepowered/asm/mixin/injection/At;");
        from.visit("value", "INVOKE");
        from.visit("target", "Lbfl;E()V");
        slice.visit("from", from);
        redirect.visit("slice", slice);
        org.objectweb.asm.tree.AnnotationNode at =
                new org.objectweb.asm.tree.AnnotationNode(
                        "Lorg/spongepowered/asm/mixin/injection/At;");
        at.visit("value", "FIELD");
        at.visit("target", "Lave;h:Lbew;");
        redirect.visit("at", at);
        check(
                "redirect at: the field, not the slice",
                new MixinScan.Redirected("ave", "h", "Lbew;", true),
                MixinScan.redirected(redirect, java.util.Map.of()));
        org.objectweb.asm.tree.AnnotationNode ctor =
                new org.objectweb.asm.tree.AnnotationNode(REDIRECT);
        org.objectweb.asm.tree.AnnotationNode newAt =
                new org.objectweb.asm.tree.AnnotationNode(
                        "Lorg/spongepowered/asm/mixin/injection/At;");
        newAt.visit("value", "NEW");
        newAt.visit("target", "Lavo;<init>(I)V");
        // declared as an array of @At, as the compiled annotation holds it
        org.objectweb.asm.AnnotationVisitor ats = ctor.visitArray("at");
        ats.visitAnnotation(null, newAt.desc);
        ((org.objectweb.asm.tree.AnnotationNode) ((java.util.List<?>) ctor.values.get(1)).get(0))
                        .values =
                newAt.values;
        check(
                "redirect at NEW: the constructor",
                new MixinScan.Redirected("avo", "<init>", "(I)V", false),
                MixinScan.redirected(ctor, java.util.Map.of()));
    }

    private static void check(String what, Object want, Object got) {
        if (!java.util.Objects.equals(want, got)) {
            failures++;
            System.out.println("FAIL " + what + ": expected " + want + ", got " + got);
        }
    }

    private static void put(JarOutputStream out, String name, String text) throws IOException {
        out.putNextEntry(new JarEntry(name));
        out.write(text.getBytes(StandardCharsets.UTF_8));
        out.closeEntry();
    }

    private static byte[] mixinClass(String target, Ann ann) {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(
                Opcodes.V25,
                Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT,
                "t/mixin/M",
                null,
                "java/lang/Object",
                null);
        AnnotationVisitor mixin = cw.visitAnnotation("Lorg/spongepowered/asm/mixin/Mixin;", false);
        AnnotationVisitor value = mixin.visitArray("value");
        value.visit(null, Type.getObjectType(target));
        value.visitEnd();
        mixin.visitEnd();
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PRIVATE, "handler", "()V", null, null);
        AnnotationVisitor a = mv.visitAnnotation(ann.desc(), false);
        AnnotationVisitor methods = a.visitArray("method");
        methods.visit(null, ann.method());
        methods.visitEnd();
        AnnotationVisitor at =
                a.visitAnnotation("at", "Lorg/spongepowered/asm/mixin/injection/At;");
        at.visit("value", ann.at() == null ? "HEAD" : "INVOKE");
        if (ann.at() != null) {
            at.visit("target", ann.at());
        }
        at.visitEnd();
        a.visitEnd();
        mv.visitCode();
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 1);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static void check(String what, String wantKey, MixinScan.Result r) {
        if (wantKey == null ? r.failureKey != null : !wantKey.equals(r.failureKey)) {
            failures++;
            System.out.println(
                    "FAIL "
                            + what
                            + ": expected "
                            + wantKey
                            + ", got "
                            + r.failureKey
                            + " "
                            + java.util.Arrays.toString(r.failureArgs));
        }
    }
}
