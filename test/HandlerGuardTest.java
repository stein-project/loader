/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * The failure guard (HandlerGuard and HandlerExits, D12) on a class built here, without the game or
 * Mixin: each kind of handler runs while its mod is on; while it is off (or after its first
 * exception) each takes the right way out; and what the original operation throws inside a handler
 * passes through without blaming the mod. Exits 0 when all is well, 1 on failure.
 */
public final class HandlerGuardTest {

    private static int failures;

    private static final String OP = "com/llamalad7/mixinextras/injector/wrapoperation/Operation";

    public static void main(String[] args) throws Exception {
        Class<?> c = guarded();
        Method modify = c.getMethod("modify$a$testmod$m", int.class, boolean.class);
        Method modifyFull = c.getMethod("modify$c$testmod$f", int.class, int.class, boolean.class);
        Method inject = c.getMethod("handler$a$testmod$i", boolean.class);
        Method cond = c.getMethod("wrapWithCondition$a$testmod$c", boolean.class);
        Method redirect = c.getMethod("redirect$a$testmod$r", int.class, boolean.class);
        Method redirectThrowing = c.getMethod("redirect$b$testmod$t", boolean.class);
        Method wrap = c.getMethod("wrapOperation$a$testmod$w", int.class, Operation.class);
        Method newRedirect = c.getMethod("redirect$n$testmod$k", String.class, boolean.class);
        Method getRedirect = c.getMethod("redirect$g$testmod$gf", boolean.class);
        Method putRedirect = c.getMethod("redirect$p$testmod$pf", int.class, boolean.class);
        Method other = c.getMethod("other", boolean.class);

        // on: the handlers run
        Guard.init(new String[] {"testmod"});
        check("modify runs", 6, modify.invoke(null, 3, false));
        check("inject runs", null, inject.invoke(null, false));
        check("redirect runs", 100, redirect.invoke(null, -5, false));
        check("condition runs", false, cond.invoke(null, false));
        Operation<Integer> plusOne = a -> (Integer) a[0] + 1;
        check("wrapOperation runs", 13, wrap.invoke(null, 5, plusOne));

        // the original throws inside the handler: it passes, the mod is not blamed
        Operation<Integer> throwing =
                a -> {
                    throw new IllegalArgumentException("original");
                };
        check("wrapped original's throwable passes", "original", thrown(wrap, 5, throwing));
        check(
                "redirected original's throwable passes",
                "original",
                thrown(redirectThrowing, false));
        check("mod not blamed for the original", false, Guard.off[0]);

        // the handler throws: the mod is off, the way out is taken
        check("modify throws: original value", 3, modify.invoke(null, 3, true));
        check("mod is off", true, Guard.off[0]);
        check("modify while off: original", 7, modify.invoke(null, 7, false));
        check(
                "@ModifyArg full form while off: args[index]",
                42,
                modifyFull.invoke(null, 1, 42, false));
        check("inject while off: returns", null, inject.invoke(null, true));
        check("condition while off: true", true, cond.invoke(null, false));
        check("redirect while off: the original call", 5, redirect.invoke(null, -5, false));
        check("wrapOperation while off: the original", 6, wrap.invoke(null, 5, plusOne));
        check(
                "NEW redirect while off: the constructor",
                "abc",
                String.valueOf(newRedirect.invoke(null, "abc", false)));
        c.getField("counter").setInt(null, 17);
        check("field read while off: the field", 17, getRedirect.invoke(null, false));
        putRedirect.invoke(null, 23, false);
        check("field write while off: written", 23, c.getField("counter").getInt(null));
        check("not a handler: untouched", 1, other.invoke(null, false));

        Guard.init(new String[] {"testmod"});
        check("condition throws: true", true, cond.invoke(null, true));
        System.out.println(
                failures == 0
                        ? "HandlerGuard: rules ok"
                        : "HandlerGuard: " + failures + " failure(s)");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static Object thrown(Method m, Object... args) throws IllegalAccessException {
        try {
            m.invoke(null, args);
            return "nothing thrown";
        } catch (InvocationTargetException e) {
            return e.getCause().getMessage();
        }
    }

    /** The test class after the guard, defined in a loader of its own. */
    private static Class<?> guarded() {
        ClassNode cn = new ClassNode();
        new ClassReader(target()).accept(cn, 0);
        new HandlerGuard(new Owners()).postApply(new Context(cn));
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        byte[] bytes = cw.toByteArray();
        return new ClassLoader(HandlerGuardTest.class.getClassLoader()) {
            Class<?> define() {
                return defineClass("T", bytes, 0, bytes.length);
            }
        }.define();
    }

    /** All the handlers belong to one mod; the redirects name what they replaced. */
    private static final class Owners implements HandlerGuard.Owners {
        @Override
        public int modIndexOf(String mixinClass) {
            return mixinClass.startsWith("t.mixin.") ? 0 : -1;
        }

        @Override
        public org.objectweb.asm.tree.AnnotationNode injector(
                String mixinClass, MethodNode handler) {
            // the test keeps the name of each handler in the annotation's "method"
            org.objectweb.asm.tree.AnnotationNode a =
                    new org.objectweb.asm.tree.AnnotationNode(
                            handler.name.startsWith("modify$c")
                                    ? "Lorg/spongepowered/asm/mixin/injection/ModifyArg;"
                                    : "Lorg/spongepowered/asm/mixin/injection/Redirect;");
            a.visit("method", handler.name);
            if (handler.name.startsWith("modify$c")) {
                a.visit("index", 1);
            }
            return a;
        }

        @Override
        public MixinScan.Redirected redirectTarget(
                String mixinClass, org.objectweb.asm.tree.AnnotationNode redirect) {
            Object name = redirect.values.get(1);
            return switch (String.valueOf(name)) {
                case "redirect$a$testmod$r" ->
                        new MixinScan.Redirected("java/lang/Math", "abs", "(I)I", false);
                case "redirect$b$testmod$t" -> new MixinScan.Redirected("T", "orig", "()V", false);
                case "redirect$n$testmod$k" ->
                        new MixinScan.Redirected(
                                "java/lang/StringBuilder",
                                "<init>",
                                "(Ljava/lang/String;)V",
                                false);
                case "redirect$g$testmod$gf", "redirect$p$testmod$pf" ->
                        new MixinScan.Redirected("T", "counter", "I", true);
                default -> null;
            };
        }

        @Override
        public boolean isInterface(String owner) {
            return false;
        }

        @Override
        public Boolean isStatic(String owner, String name, String desc, boolean field) {
            return true;
        }
    }

    private record Context(ClassNode node) implements ITargetClassContext {
        @Override
        public ClassInfo getClassInfo() {
            return null;
        }

        @Override
        public ClassNode getClassNode() {
            return node;
        }
    }

    /** A class with merged handlers of each kind; each throws when its boolean is true. */
    private static byte[] target() {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V25, Opcodes.ACC_PUBLIC, "T", null, "java/lang/Object", null);
        cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "counter", "I", null, null)
                .visitEnd();
        MethodVisitor mv =
                cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "orig", "()V", null, null);
        mv.visitCode();
        throwNew(mv, "java/lang/IllegalArgumentException", "original");
        end(mv);
        // modify: x * 2
        mv = method(cw, "modify$a$testmod$m", "(IZ)I");
        throwIf(mv, 1);
        mv.visitVarInsn(Opcodes.ILOAD, 0);
        mv.visitInsn(Opcodes.ICONST_2);
        mv.visitInsn(Opcodes.IMUL);
        mv.visitInsn(Opcodes.IRETURN);
        end(mv);
        // @ModifyArg(index = 1) in the full-argument form: returns 99
        mv = method(cw, "modify$c$testmod$f", "(IIZ)I");
        throwIf(mv, 2);
        mv.visitIntInsn(Opcodes.BIPUSH, 99);
        mv.visitInsn(Opcodes.IRETURN);
        end(mv);
        mv = method(cw, "handler$a$testmod$i", "(Z)V");
        throwIf(mv, 0);
        mv.visitInsn(Opcodes.RETURN);
        end(mv);
        mv = method(cw, "wrapWithCondition$a$testmod$c", "(Z)Z");
        throwIf(mv, 0);
        mv.visitInsn(Opcodes.ICONST_0);
        mv.visitInsn(Opcodes.IRETURN);
        end(mv);
        // redirect of Math.abs: returns 100
        mv = method(cw, "redirect$a$testmod$r", "(IZ)I");
        throwIf(mv, 1);
        mv.visitIntInsn(Opcodes.BIPUSH, 100);
        mv.visitInsn(Opcodes.IRETURN);
        end(mv);
        // redirect that calls its original, which throws
        mv = method(cw, "redirect$b$testmod$t", "(Z)V");
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, "T", "orig", "()V", false);
        mv.visitInsn(Opcodes.RETURN);
        end(mv);
        // wrapOperation: original.call(x) * 2 + 1
        mv = method(cw, "wrapOperation$a$testmod$w", "(IL" + OP + ";)I");
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/Object");
        mv.visitInsn(Opcodes.DUP);
        mv.visitInsn(Opcodes.ICONST_0);
        mv.visitVarInsn(Opcodes.ILOAD, 0);
        mv.visitMethodInsn(
                Opcodes.INVOKESTATIC,
                "java/lang/Integer",
                "valueOf",
                "(I)Ljava/lang/Integer;",
                false);
        mv.visitInsn(Opcodes.AASTORE);
        mv.visitMethodInsn(
                Opcodes.INVOKEINTERFACE,
                OP,
                "call",
                "([Ljava/lang/Object;)Ljava/lang/Object;",
                true);
        mv.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Integer");
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Integer", "intValue", "()I", false);
        mv.visitInsn(Opcodes.ICONST_2);
        mv.visitInsn(Opcodes.IMUL);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitInsn(Opcodes.IADD);
        mv.visitInsn(Opcodes.IRETURN);
        end(mv);
        // redirect of NEW StringBuilder(String): returns null
        mv = method(cw, "redirect$n$testmod$k", "(Ljava/lang/String;Z)Ljava/lang/StringBuilder;");
        throwIf(mv, 1);
        mv.visitInsn(Opcodes.ACONST_NULL);
        mv.visitInsn(Opcodes.ARETURN);
        end(mv);
        // redirect of a static field read (returns -1) and write (drops it)
        mv = method(cw, "redirect$g$testmod$gf", "(Z)I");
        throwIf(mv, 0);
        mv.visitInsn(Opcodes.ICONST_M1);
        mv.visitInsn(Opcodes.IRETURN);
        end(mv);
        mv = method(cw, "redirect$p$testmod$pf", "(IZ)V");
        throwIf(mv, 1);
        mv.visitInsn(Opcodes.RETURN);
        end(mv);
        mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "other", "(Z)I", null, null);
        merged(mv);
        mv.visitCode();
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitInsn(Opcodes.IRETURN);
        end(mv);
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static MethodVisitor method(ClassWriter cw, String name, String desc) {
        MethodVisitor mv =
                cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, name, desc, null, null);
        merged(mv);
        mv.visitCode();
        return mv;
    }

    private static void merged(MethodVisitor mv) {
        AnnotationVisitor a =
                mv.visitAnnotation(
                        "Lorg/spongepowered/asm/mixin/transformer/meta/MixinMerged;", false);
        a.visit("mixin", "t.mixin.M");
        a.visitEnd();
    }

    private static void throwIf(MethodVisitor mv, int slot) {
        Label go = new Label();
        mv.visitVarInsn(Opcodes.ILOAD, slot);
        mv.visitJumpInsn(Opcodes.IFEQ, go);
        throwNew(mv, "java/lang/IllegalStateException", "thrown on purpose by the test");
        mv.visitLabel(go);
    }

    private static void throwNew(MethodVisitor mv, String type, String message) {
        mv.visitTypeInsn(Opcodes.NEW, type);
        mv.visitInsn(Opcodes.DUP);
        mv.visitLdcInsn(message);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, type, "<init>", "(Ljava/lang/String;)V", false);
        mv.visitInsn(Opcodes.ATHROW);
    }

    private static void end(MethodVisitor mv) {
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    private static void check(String what, Object want, Object got) {
        if (want == null ? got != null : !want.equals(got)) {
            failures++;
            System.out.println("FAIL " + what + ": expected " + want + ", got " + got);
        }
    }
}
