/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Mods that draw with OpenGL directly: any call to an OpenGL class of LWJGL ({@code GL11}, {@code
 * GL20}, the ARB and EXT extensions...), to the game's GL state cache ({@code GlStateManager},
 * {@code OpenGlHelper}, {@code GLAllocation}) or to the game's immediate vertex drawing ({@code
 * Tessellator}, {@code WorldRenderer}), in any class of the jar, mixin classes included.
 *
 * <p>Under the Stein renderer the world, the HUD and the screens are recorded and replayed, and the
 * Vulkan backend has no OpenGL at all: such a call draws nothing, draws in the wrong place, or
 * breaks the frame. Mods draw through the API ({@code Render}, {@code WorldRender}, {@code Mesh},
 * {@code Blend}) and the drawing descriptions; a mod that does not is listed as incompatible, with
 * the first call found as the reason.
 *
 * <p>The jar is read as the author built it (before ModPatch, which would hide part of the calls
 * behind the Bridge's own). The window classes of LWJGL ({@code Display}, {@code DisplayMode},
 * {@code PixelFormat}) are not drawing and stay allowed.
 */
final class DirectGl {

    /** LWJGL's OpenGL entry points: GLxx, the extensions and the context. */
    private static final Pattern LWJGL_GL =
            Pattern.compile(
                    "org/lwjgl/opengl/(GL[0-9].*|ARB.*|EXT.*|NV.*|AMD.*|KHR.*|ATI.*|APPLE.*"
                            + "|INTEL.*|GLContext|GLSync|ContextCapabilities)");

    /**
     * The game's drawing classes, by their obfuscated 1.8.9 names (what a built mod references),
     * and how the reason names them. Written as text on purpose: a class literal would load these
     * game classes while the core is still choosing mods, before Mixin can transform them.
     */
    private static final Map<String, String> GAME =
            Map.of(
                    "bfl", "GlStateManager",
                    "bqs", "OpenGlHelper",
                    "avd", "GLAllocation",
                    "bfx", "Tessellator",
                    "bfd", "WorldRenderer");

    private DirectGl() {}

    /**
     * The mod's first direct OpenGL call, as the reason shows it ({@code "GL11.glBegin"}, {@code
     * "GlStateManager"}), or null.
     */
    static String first(File jar) throws IOException {
        String[] found = {null};
        try (ZipFile z = new ZipFile(jar)) {
            Enumeration<? extends ZipEntry> entries = z.entries();
            while (entries.hasMoreElements() && found[0] == null) {
                ZipEntry e = entries.nextElement();
                if (!e.getName().endsWith(".class")) {
                    continue;
                }
                byte[] bytes;
                try (InputStream in = z.getInputStream(e)) {
                    bytes = in.readAllBytes();
                }
                new ClassReader(bytes)
                        .accept(new Scan(found), ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            }
        }
        return found[0];
    }

    /** The reason for a call to {@code owner.method}, or null when it is not OpenGL. */
    static String reason(String owner, String method) {
        if (LWJGL_GL.matcher(owner).matches()) {
            return owner.substring(owner.lastIndexOf('/') + 1) + "." + method;
        }
        return GAME.get(owner);
    }

    /** Notes the first OpenGL call or method handle of a class. */
    private static final class Scan extends ClassVisitor {
        private final String[] found;

        Scan(String[] found) {
            super(Opcodes.ASM9);
            this.found = found;
        }

        @Override
        public MethodVisitor visitMethod(
                int access, String name, String desc, String signature, String[] exceptions) {
            return new MethodVisitor(Opcodes.ASM9) {
                @Override
                public void visitMethodInsn(
                        int opcode, String owner, String method, String mdesc, boolean itf) {
                    if (found[0] == null) {
                        found[0] = reason(owner, method);
                    }
                }

                @Override
                public void visitFieldInsn(int opcode, String owner, String field, String fdesc) {
                    // static constants are inlined by javac; a field read is the game's state
                    // (OpenGlHelper's texture units, a WorldRenderer's buffer)
                    if (found[0] == null && GAME.containsKey(owner)) {
                        found[0] = GAME.get(owner);
                    }
                }
            };
        }
    }
}
