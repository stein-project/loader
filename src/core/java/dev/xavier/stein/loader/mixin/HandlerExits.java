/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.mixin;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.Map;
import java.util.Set;

/**
 * The way out of a mod's handler while the mod is off or failed (D12, D13): the code that leaves
 * the game as if the mod were not there.
 *
 * <ul>
 *   <li>{@code @Inject}, {@code @ModifyArgs}: return.
 *   <li>{@code @ModifyArg}: the argument it changes ({@code index}, or the one argument of its
 *       type); {@code @ModifyVariable}, {@code @ModifyConstant}, {@code @ModifyReturnValue},
 *       {@code @ModifyExpressionValue}, {@code @ModifyReceiver}: the original value.
 *   <li>{@code @WrapWithCondition}: true, the call happens.
 *   <li>{@code @WrapOperation}, {@code @WrapMethod}: the original operation.
 *   <li>{@code @Redirect}: the original method call, constructor ({@code NEW}) or field read or
 *       write. When the original cannot be told for sure (an unknown member), zero or null.
 * </ul>
 */
final class HandlerExits {

    private static final Set<String> KINDS =
            Set.of(
                    "handler",
                    "args",
                    "modify",
                    "localvar",
                    "constant",
                    "modifyReturnValue",
                    "modifyExpressionValue",
                    "modifyReceiver",
                    "wrapWithCondition",
                    "wrapOperation",
                    "wrapMethod",
                    "redirect");

    private static final String MODIFY_ARG = "Lorg/spongepowered/asm/mixin/injection/ModifyArg;";

    private final HandlerGuard.Owners owners;
    private final MethodNode m;
    private final String kind;
    private final AnnotationNode injector;
    private final MixinScan.Redirected redirected;
    private final Type[] args;
    private final Type ret;
    private final int first;

    HandlerExits(
            HandlerGuard.Owners owners,
            MethodNode m,
            String kind,
            AnnotationNode injector,
            MixinScan.Redirected redirected) {
        this.owners = owners;
        this.m = m;
        this.kind = kind;
        this.injector = injector;
        this.redirected = redirected;
        this.args = Type.getArgumentTypes(m.desc);
        this.ret = Type.getReturnType(m.desc);
        this.first = (m.access & Opcodes.ACC_STATIC) != 0 ? 0 : 1;
    }

    /** The injector kind of a merged handler, from the prefix Mixin gives its name; or null. */
    static String kind(MethodNode m) {
        int dollar = m.name.indexOf('$');
        if (dollar <= 0) {
            return null; // not an injector handler: an overwrite, an accessor, a helper
        }
        String k = m.name.substring(0, dollar);
        return KINDS.contains(k) ? k : null;
    }

    /** A fresh copy of the way out (it ends with the return). */
    InsnList code() {
        InsnList out = new InsnList();
        boolean done =
                switch (kind) {
                    case "handler", "args" -> false;
                    case "modify" -> argument(out, modifyArgIndex());
                    case "localvar",
                            "constant",
                            "modifyReturnValue",
                            "modifyExpressionValue",
                            "modifyReceiver" ->
                            argument(out, args.length > 0 && sameKind(args[0], ret) ? 0 : -1);
                    case "wrapWithCondition" -> condition(out);
                    case "wrapOperation", "wrapMethod" -> operation(out);
                    case "redirect" -> redirect(out);
                    default -> false;
                };
        if (!done) {
            out.clear();
            zero(out, ret);
        }
        out.add(new InsnNode(ret.getOpcode(Opcodes.IRETURN)));
        return out;
    }

    /** {@code @ModifyArg}: its {@code index}, else the one argument of the returned type. */
    private int modifyArgIndex() {
        if (args.length == 1) {
            return sameKind(args[0], ret) ? 0 : -1;
        }
        java.util.List<AnnotationNode> annotations =
                new java.util.ArrayList<>(MixinScan.annotations(m));
        if (injector != null) {
            annotations.add(injector);
        }
        for (AnnotationNode a : annotations) {
            if (MODIFY_ARG.equals(a.desc) && a.values != null) {
                for (int k = 0; k + 1 < a.values.size(); k += 2) {
                    if ("index".equals(a.values.get(k))
                            && a.values.get(k + 1) instanceof Integer i
                            && i >= 0
                            && i < args.length
                            && sameKind(args[i], ret)) {
                        return i;
                    }
                }
            }
        }
        int found = -1;
        for (int i = 0; i < args.length; i++) {
            if (sameKind(args[i], ret)) {
                if (found >= 0) {
                    return -1; // two candidates: cannot tell which one the mod changes
                }
                found = i;
            }
        }
        return found;
    }

    private boolean argument(InsnList out, int index) {
        if (index < 0) {
            return false;
        }
        out.add(load(index));
        return true;
    }

    private boolean condition(InsnList out) {
        if (ret.getSort() != Type.BOOLEAN) {
            return false;
        }
        out.add(new InsnNode(Opcodes.ICONST_1));
        return true;
    }

    /** {@code operation.call(new Object[] {arguments before it})}. */
    private boolean operation(InsnList out) {
        int op = -1;
        for (int i = 0; i < args.length; i++) {
            if (args[i].getSort() == Type.OBJECT
                    && HandlerGuard.OPERATION_TYPE.equals(args[i].getInternalName())) {
                op = i;
                break;
            }
        }
        if (op < 0) {
            return false;
        }
        out.add(load(op));
        out.add(push(op));
        out.add(new TypeInsnNode(Opcodes.ANEWARRAY, "java/lang/Object"));
        for (int i = 0; i < op; i++) {
            out.add(new InsnNode(Opcodes.DUP));
            out.add(push(i));
            out.add(load(i));
            box(out, args[i]);
            out.add(new InsnNode(Opcodes.AASTORE));
        }
        out.add(
                new MethodInsnNode(
                        Opcodes.INVOKEINTERFACE,
                        HandlerGuard.OPERATION_TYPE,
                        "call",
                        "([Ljava/lang/Object;)Ljava/lang/Object;",
                        true));
        if (ret.getSort() == Type.VOID) {
            out.add(new InsnNode(Opcodes.POP));
        } else {
            unbox(out, ret);
        }
        return true;
    }

    /** The original call, constructor or field access a {@code @Redirect} replaced. */
    private boolean redirect(InsnList out) {
        MixinScan.Redirected r = redirected;
        if (r == null || r.owner() == null) {
            return false;
        }
        if ("<init>".equals(r.name())) {
            return construct(out, r);
        }
        if (r.desc() == null) {
            return false;
        }
        Boolean isStatic = owners.isStatic(r.owner(), r.name(), r.desc(), r.field());
        if (isStatic == null) {
            return false; // unsure: zero is safer than a wrong call
        }
        return r.field() ? field(out, r, isStatic) : invoke(out, r, isStatic);
    }

    private boolean invoke(InsnList out, MixinScan.Redirected r, boolean isStatic) {
        Type[] targetArgs = Type.getArgumentTypes(r.desc());
        Type targetRet = Type.getReturnType(r.desc());
        int receiver = isStatic ? 0 : 1;
        if (args.length < targetArgs.length + receiver || !returns(targetRet)) {
            return false;
        }
        if (!isStatic && !loadAs(out, 0, Type.getObjectType(r.owner()))) {
            return false;
        }
        for (int i = 0; i < targetArgs.length; i++) {
            if (!loadAs(out, i + receiver, targetArgs[i])) {
                return false;
            }
        }
        boolean itf = owners.isInterface(r.owner());
        int op =
                isStatic
                        ? Opcodes.INVOKESTATIC
                        : itf ? Opcodes.INVOKEINTERFACE : Opcodes.INVOKEVIRTUAL;
        out.add(new MethodInsnNode(op, r.owner(), r.name(), r.desc(), itf));
        castResult(out, targetRet);
        return true;
    }

    private boolean construct(InsnList out, MixinScan.Redirected r) {
        if (ret.getSort() != Type.OBJECT) {
            return false;
        }
        String desc = r.desc();
        if (desc == null) {
            StringBuilder b = new StringBuilder("(");
            for (Type t : args) {
                b.append(t.getDescriptor());
            }
            desc = b.append(")V").toString();
        }
        Type[] ctorArgs = Type.getArgumentTypes(desc);
        if (args.length < ctorArgs.length) {
            return false;
        }
        out.add(new TypeInsnNode(Opcodes.NEW, r.owner()));
        out.add(new InsnNode(Opcodes.DUP));
        for (int i = 0; i < ctorArgs.length; i++) {
            if (!loadAs(out, i, ctorArgs[i])) {
                return false;
            }
        }
        out.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, r.owner(), "<init>", desc, false));
        castResult(out, Type.getObjectType(r.owner()));
        return true;
    }

    private boolean field(InsnList out, MixinScan.Redirected r, boolean isStatic) {
        Type type = Type.getType(r.desc());
        int receiver = isStatic ? 0 : 1;
        if (!isStatic && (args.length < 1 || !loadAs(out, 0, Type.getObjectType(r.owner())))) {
            return false;
        }
        if (ret.getSort() == Type.VOID) {
            // a write: the value follows the receiver
            if (args.length < receiver + 1 || !loadAs(out, receiver, type)) {
                return false;
            }
            out.add(
                    new FieldInsnNode(
                            isStatic ? Opcodes.PUTSTATIC : Opcodes.PUTFIELD,
                            r.owner(),
                            r.name(),
                            r.desc()));
            return true;
        }
        if (!returns(type)) {
            return false;
        }
        out.add(
                new FieldInsnNode(
                        isStatic ? Opcodes.GETSTATIC : Opcodes.GETFIELD,
                        r.owner(),
                        r.name(),
                        r.desc()));
        castResult(out, type);
        return true;
    }

    /** Can the handler return what the original gives ({@code t})? */
    private boolean returns(Type t) {
        if (t.getSort() == Type.VOID || ret.getSort() == Type.VOID) {
            return t.getSort() == ret.getSort();
        }
        return isReference(t) ? isReference(ret) : t.equals(ret);
    }

    private void castResult(InsnList out, Type produced) {
        if (isReference(ret) && !ret.equals(produced) && !ret.equals(OBJECT)) {
            out.add(new TypeInsnNode(Opcodes.CHECKCAST, ret.getInternalName()));
        }
    }

    /** Loads handler argument {@code i} as {@code want} (a cast for references); false if unfit. */
    private boolean loadAs(InsnList out, int i, Type want) {
        if (i >= args.length) {
            return false;
        }
        Type have = args[i];
        if (isReference(want) != isReference(have) || (!isReference(want) && !want.equals(have))) {
            return false;
        }
        out.add(load(i));
        if (isReference(want) && !want.equals(have)) {
            out.add(new TypeInsnNode(Opcodes.CHECKCAST, want.getInternalName()));
        }
        return true;
    }

    private static final Type OBJECT = Type.getType(Object.class);

    private static boolean isReference(Type t) {
        return t.getSort() == Type.OBJECT || t.getSort() == Type.ARRAY;
    }

    private static boolean sameKind(Type a, Type b) {
        return a.getSort() == b.getSort() && (!isReference(a) || a.equals(b) || b.equals(OBJECT));
    }

    private VarInsnNode load(int index) {
        int slot = first;
        for (int i = 0; i < index; i++) {
            slot += args[i].getSize();
        }
        return new VarInsnNode(args[index].getOpcode(Opcodes.ILOAD), slot);
    }

    private static void zero(InsnList out, Type t) {
        switch (t.getSort()) {
            case Type.VOID -> {}
            case Type.LONG -> out.add(new InsnNode(Opcodes.LCONST_0));
            case Type.FLOAT -> out.add(new InsnNode(Opcodes.FCONST_0));
            case Type.DOUBLE -> out.add(new InsnNode(Opcodes.DCONST_0));
            case Type.OBJECT, Type.ARRAY -> out.add(new InsnNode(Opcodes.ACONST_NULL));
            default -> out.add(new InsnNode(Opcodes.ICONST_0));
        }
    }

    static AbstractInsnNode push(int v) {
        if (v >= -1 && v <= 5) {
            return new InsnNode(Opcodes.ICONST_0 + v);
        }
        if (v >= Byte.MIN_VALUE && v <= Byte.MAX_VALUE) {
            return new IntInsnNode(Opcodes.BIPUSH, v);
        }
        if (v >= Short.MIN_VALUE && v <= Short.MAX_VALUE) {
            return new IntInsnNode(Opcodes.SIPUSH, v);
        }
        return new LdcInsnNode(v);
    }

    private static final Map<Integer, String[]> BOXES =
            Map.of(
                    Type.BOOLEAN, new String[] {"java/lang/Boolean", "booleanValue"},
                    Type.BYTE, new String[] {"java/lang/Byte", "byteValue"},
                    Type.CHAR, new String[] {"java/lang/Character", "charValue"},
                    Type.SHORT, new String[] {"java/lang/Short", "shortValue"},
                    Type.INT, new String[] {"java/lang/Integer", "intValue"},
                    Type.LONG, new String[] {"java/lang/Long", "longValue"},
                    Type.FLOAT, new String[] {"java/lang/Float", "floatValue"},
                    Type.DOUBLE, new String[] {"java/lang/Double", "doubleValue"});

    private static void box(InsnList out, Type t) {
        String[] b = BOXES.get(t.getSort());
        if (b != null) {
            out.add(
                    new MethodInsnNode(
                            Opcodes.INVOKESTATIC,
                            b[0],
                            "valueOf",
                            "(" + t.getDescriptor() + ")L" + b[0] + ";",
                            false));
        }
    }

    private static void unbox(InsnList out, Type t) {
        String[] b = BOXES.get(t.getSort());
        if (b != null) {
            out.add(new TypeInsnNode(Opcodes.CHECKCAST, b[0]));
            out.add(
                    new MethodInsnNode(
                            Opcodes.INVOKEVIRTUAL, b[0], b[1], "()" + t.getDescriptor(), false));
        } else {
            out.add(new TypeInsnNode(Opcodes.CHECKCAST, t.getInternalName()));
        }
    }
}
