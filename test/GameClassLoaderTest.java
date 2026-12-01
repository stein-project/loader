/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.launch;

import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.File;
import java.net.URL;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * The game's class loader (GameClassLoader) without the game: a class whose transformation throws
 * still loads as the files hold it and the failure is reported (D12); the classes Mixin generates
 * ({@code org.spongepowered.asm.synthetic}) are defined here, not taken from the launch's loader;
 * JDK packages come from the platform. Exits 0 when all is well, 1 on failure.
 */
public final class GameClassLoaderTest {

    private static int failures;

    public static void main(String[] args) throws Exception {
        File dir = Files.createTempDirectory("gameloader").toFile();
        write(dir, "p/A", 7);
        GameClassLoader loader =
                new GameClassLoader(
                        new URL[] {dir.toURI().toURL()},
                        GameClassLoaderTest.class.getClassLoader());
        List<String> failed = new ArrayList<>();
        byte[] synthetic = classBytes("org/spongepowered/asm/synthetic/args/Args$1", 3);
        loader.transformer(
                new GameClassLoader.Transformer() {
                    @Override
                    public byte[] transform(String name, byte[] bytes) {
                        if (bytes == null) {
                            return name.equals("org.spongepowered.asm.synthetic.args.Args$1")
                                    ? synthetic
                                    : null;
                        }
                        throw new IllegalStateException("broken mixin");
                    }

                    @Override
                    public void failed(String name, Throwable error) {
                        failed.add(name);
                    }
                });
        Class<?> a = loader.loadClass("p.A");
        check("class loads after its transformation threw", 7, a.getMethod("v").invoke(null));
        check("the failure was reported", List.of("p.A"), failed);
        check("defined by the game loader", loader, a.getClassLoader());
        Class<?> s = loader.loadClass("org.spongepowered.asm.synthetic.args.Args$1");
        check("Mixin's synthetic classes are the game loader's", loader, s.getClassLoader());
        check(
                "not shared",
                false,
                GameClassLoader.shared("org.spongepowered.asm.synthetic.args.X"));
        check(
                "Mixin itself shared",
                true,
                GameClassLoader.shared("org.spongepowered.asm.mixin.Mixin"));
        check(
                "javax from the platform",
                ClassLoader.getPlatformClassLoader().loadClass("javax.sql.DataSource"),
                loader.loadClass("javax.sql.DataSource"));
        System.out.println(
                failures == 0
                        ? "GameClassLoader: rules ok"
                        : "GameClassLoader: " + failures + " failure(s)");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void write(File dir, String internal, int value) throws Exception {
        File f = new File(dir, internal + ".class");
        f.getParentFile().mkdirs();
        Files.write(f.toPath(), classBytes(internal, value));
    }

    /** A class with {@code public static int v()} returning {@code value}. */
    private static byte[] classBytes(String internal, int value) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V25, Opcodes.ACC_PUBLIC, internal, null, "java/lang/Object", null);
        MethodVisitor mv =
                cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "v", "()I", null, null);
        mv.visitCode();
        mv.visitIntInsn(Opcodes.BIPUSH, value);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static void check(String what, Object want, Object got) {
        if (!java.util.Objects.equals(want, got)) {
            failures++;
            System.out.println("FAIL " + what + ": expected " + want + ", got " + got);
        }
    }
}
