/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.mixin;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;

import java.util.ArrayList;
import java.util.List;

/**
 * The failure guard (D12): after Mixin merged the mods' handlers into a game class, each handler of
 * a mod gets a check at its start ({@link Guard#off}: the mod is off, take the way out, {@link
 * HandlerExits}) and a catch of everything it throws (the first exception turns the mod off and
 * takes the way out).
 *
 * <p>What the original operation throws is not the mod's fault: the calls of a handler to the
 * original ({@code Operation.call} of {@code @WrapOperation}/{@code @WrapMethod}, the redirected
 * call of {@code @Redirect}) mark what they throw ({@link Guard#pass}), and the guard lets a marked
 * throwable through untouched, without blaming the mod or calling the original again. The game
 * throws on purpose in places (the packet handlers hand themselves to the main thread by throwing).
 *
 * <p>{@code @Overwrite} methods are not guarded: they replace the game's method, so there is no
 * original to fall back on; they stay active while their mod is off.
 *
 * <p>The check costs a static array read and a branch per handler call; the catch costs nothing
 * until something is thrown.
 */
final class HandlerGuard implements IExtension {

    static final String GUARD = "dev/xavier/stein/loader/mixin/Guard";
    private static final String MERGED =
            "Lorg/spongepowered/asm/mixin/transformer/meta/MixinMerged;";
    static final String OPERATION_TYPE =
            "com/llamalad7/mixinextras/injector/wrapoperation/Operation";

    /** Who a mixin class belongs to, what a redirect replaced, and facts about game members. */
    interface Owners {
        /** The Guard index of the mod a mixin class (dot form) belongs to, or -1. */
        int modIndexOf(String mixinClass);

        /**
         * The injector annotation of a merged handler, read from its mixin class (Mixin does not
         * keep it on the merged method); null when unknown.
         */
        AnnotationNode injector(String mixinClass, MethodNode handler);

        /** What a {@code @Redirect} replaced, from its annotation; null when unknown. */
        MixinScan.Redirected redirectTarget(String mixinClass, AnnotationNode redirect);

        /** Is this class (internal name) an interface? */
        boolean isInterface(String owner);

        /** Is this member static? Null when it cannot be told. */
        Boolean isStatic(String owner, String name, String desc, boolean field);
    }

    private final Owners setup;

    HandlerGuard(Owners setup) {
        this.setup = setup;
    }

    @Override
    public boolean checkActive(MixinEnvironment environment) {
        return true;
    }

    @Override
    public void preApply(ITargetClassContext context) {}

    @Override
    public void export(MixinEnvironment env, String name, boolean force, ClassNode node) {}

    @Override
    public void postApply(ITargetClassContext context) {
        ClassNode cn = context.getClassNode();
        for (MethodNode m : cn.methods) {
            if ((m.access & Opcodes.ACC_ABSTRACT) != 0 || m.instructions.size() == 0) {
                continue;
            }
            String mixin = mergedFrom(m);
            if (mixin == null) {
                continue;
            }
            int mod = setup.modIndexOf(mixin);
            String kind = mod < 0 ? null : HandlerExits.kind(m);
            if (MixinLog.DEBUG) {
                System.out.println(
                        "[loader] guard: "
                                + cn.name
                                + "."
                                + m.name
                                + " from "
                                + mixin
                                + ": "
                                + kind);
            }
            if (kind == null) {
                continue;
            }
            AnnotationNode injector = setup.injector(mixin, m);
            MixinScan.Redirected redirected =
                    "redirect".equals(kind) && injector != null
                            ? setup.redirectTarget(mixin, injector)
                            : null;
            if (MixinLog.DEBUG && "redirect".equals(kind)) {
                System.out.println(
                        "[loader] guard: "
                                + m.name
                                + " replaced "
                                + redirected
                                + " (annotation "
                                + (injector == null ? null : injector.desc + " " + injector.values)
                                + ")");
            }
            HandlerExits exits = new HandlerExits(setup, m, kind, injector, redirected);
            wrap(m, mod, exits, redirected);
        }
    }

    /** The mixin class (dot form) a merged method came from, or null. */
    private static String mergedFrom(MethodNode m) {
        for (AnnotationNode a : MixinScan.annotations(m)) {
            if (MERGED.equals(a.desc) && a.values != null) {
                for (int k = 0; k + 1 < a.values.size(); k += 2) {
                    if ("mixin".equals(a.values.get(k))) {
                        return String.valueOf(a.values.get(k + 1));
                    }
                }
            }
        }
        return null;
    }

    private void wrap(MethodNode m, int mod, HandlerExits exits, MixinScan.Redirected redirected) {
        // First: the calls to the original mark what they throw (their handlers go first in the
        // exception table; the mod's own try/catch around them still runs after the mark).
        for (AbstractInsnNode insn : originalCalls(m, redirected)) {
            markThrows(m, insn);
        }
        LabelNode start = new LabelNode();
        LabelNode end = new LabelNode();
        LabelNode handler = new LabelNode();
        LabelNode blame = new LabelNode();
        InsnList pre = new InsnList();
        pre.add(new FieldInsnNode(Opcodes.GETSTATIC, GUARD, "off", "[Z"));
        pre.add(HandlerExits.push(mod));
        pre.add(new InsnNode(Opcodes.BALOAD));
        pre.add(new JumpInsnNode(Opcodes.IFEQ, start));
        pre.add(exits.code());
        pre.add(start);
        m.instructions.insert(pre);
        m.instructions.add(end);
        m.instructions.add(handler);
        // A throwable the original threw passes untouched.
        m.instructions.add(new InsnNode(Opcodes.DUP));
        m.instructions.add(
                new MethodInsnNode(
                        Opcodes.INVOKESTATIC, GUARD, "passes", "(Ljava/lang/Throwable;)Z", false));
        m.instructions.add(new JumpInsnNode(Opcodes.IFEQ, blame));
        m.instructions.add(new InsnNode(Opcodes.ATHROW));
        m.instructions.add(blame);
        m.instructions.add(HandlerExits.push(mod));
        m.instructions.add(
                new MethodInsnNode(
                        Opcodes.INVOKESTATIC, GUARD, "fail", "(Ljava/lang/Throwable;I)V", false));
        m.instructions.add(exits.code());
        // Last in the list: the handler's own try/catch blocks keep precedence.
        m.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, "java/lang/Throwable"));
    }

    /** The handler's calls to the original operation. */
    private static List<AbstractInsnNode> originalCalls(
            MethodNode m, MixinScan.Redirected redirected) {
        List<AbstractInsnNode> out = new ArrayList<>();
        for (AbstractInsnNode insn = m.instructions.getFirst();
                insn != null;
                insn = insn.getNext()) {
            if (insn instanceof MethodInsnNode call) {
                if (OPERATION_TYPE.equals(call.owner) && "call".equals(call.name)) {
                    out.add(insn);
                } else if (redirected != null
                        && !redirected.field()
                        && call.name.equals(redirected.name())
                        && (redirected.desc() == null || call.desc.equals(redirected.desc()))
                        && (!"<init>".equals(call.name) || call.owner.equals(redirected.owner()))) {
                    out.add(insn);
                }
            } else if (insn instanceof FieldInsnNode f
                    && redirected != null
                    && redirected.field()
                    && f.name.equals(redirected.name())
                    && (redirected.desc() == null || f.desc.equals(redirected.desc()))) {
                out.add(insn);
            }
        }
        return out;
    }

    /**
     * Around one call: what it throws is marked ({@link Guard#pass}) and thrown again from right
     * after the call, still inside the handler's own try blocks.
     */
    private static void markThrows(MethodNode m, AbstractInsnNode call) {
        LabelNode from = new LabelNode();
        LabelNode to = new LabelNode();
        LabelNode mark = new LabelNode();
        LabelNode after = new LabelNode();
        m.instructions.insertBefore(call, from);
        InsnList tail = new InsnList();
        tail.add(to);
        tail.add(new JumpInsnNode(Opcodes.GOTO, after));
        tail.add(mark);
        tail.add(
                new MethodInsnNode(
                        Opcodes.INVOKESTATIC,
                        GUARD,
                        "pass",
                        "(Ljava/lang/Throwable;)Ljava/lang/Throwable;",
                        false));
        tail.add(new InsnNode(Opcodes.ATHROW));
        tail.add(after);
        m.instructions.insert(call, tail);
        m.tryCatchBlocks.add(0, new TryCatchBlockNode(from, to, mark, "java/lang/Throwable"));
    }
}
