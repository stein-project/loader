/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.launch;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.security.CodeSigner;
import java.security.CodeSource;
import java.security.ProtectionDomain;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

/**
 * The class loader the game runs in: it loads the adapted game, its libraries, the Bridge, the
 * Loader and the mods from the same files the launcher put on the class path, and hands each class
 * to the mods' mixins before defining it.
 *
 * <p>Its parent is the platform class loader, not the application one: the application loader also
 * sees every file of the class path, and a game class it loaded by accident would be a second,
 * untransformed copy. Only the launch itself, Mixin, MixinExtras and ASM are shared with the
 * application loader ({@link #shared}), so that the engine that transforms the classes and the
 * classes the transformed code calls (callback types, the failure guard) exist once. The classes
 * Mixin generates for the game ({@code org.spongepowered.asm.synthetic}) are defined here.
 *
 * <p>Classes are read from one open {@link JarFile} per jar (the resources still go through {@link
 * URLClassLoader}).
 */
public final class GameClassLoader extends URLClassLoader {

    static {
        ClassLoader.registerAsParallelCapable();
    }

    /** Transforms the bytes of a class before it is defined; set once Mixin is ready. */
    public interface Transformer {
        /**
         * The class as it must run: {@code bytes} transformed, or a class generated from nothing
         * when {@code bytes} is null (null if there is none to generate).
         */
        byte[] transform(String name, byte[] bytes);

        /**
         * Transforming {@code name} threw: the class loads as the files hold it, and the mods whose
         * mixins target it stop (D12).
         */
        void failed(String name, Throwable error);
    }

    /** Packages loaded by the application class loader (dot form, prefix match). */
    private static final String[] SHARED = {
        "org.spongepowered.",
        "com.llamalad7.mixinextras.",
        "org.objectweb.asm.",
        "dev.xavier.stein.bridge.launch.",
        "dev.xavier.stein.loader.launch.",
        "dev.xavier.stein.loader.mixin.",
    };

    /** Classes Mixin generates for the game (argument bundles of {@code @ModifyArgs}). */
    private static final String SYNTHETIC = "org.spongepowered.asm.synthetic.";

    /** JDK packages besides java.*: the platform first, the files only if it has no such class. */
    private static final String[] PLATFORM_FIRST = {"javax.", "jdk.", "sun.", "com.sun."};

    /** One file of the class path: an open jar or a folder. */
    private static final class Source {
        final URL url;
        final JarFile jar;
        final java.io.File dir;
        volatile Manifest manifest;
        volatile boolean manifestRead;

        Source(URL url, JarFile jar, java.io.File dir) {
            this.url = url;
            this.jar = jar;
            this.dir = dir;
        }

        Manifest manifest() {
            if (!manifestRead && jar != null) {
                try {
                    manifest = jar.getManifest();
                } catch (IOException e) {
                    manifest = null;
                }
                manifestRead = true;
            }
            return manifest;
        }
    }

    private final ClassLoader app;

    private final List<Source> sources = new CopyOnWriteArrayList<>();

    private final Map<URL, ProtectionDomain> domains = new ConcurrentHashMap<>();

    private volatile Transformer transformer;

    /** True once the mixins are settled (with or without a transformer). */
    private volatile boolean ready;

    /**
     * Classes defined before the transformer was set (dot form): a mixin that targets one of them
     * would never apply.
     */
    private final Set<String> early = ConcurrentHashMap.newKeySet();

    /** Classes defined so far, for the start-up report. */
    private volatile int defined;

    GameClassLoader(URL[] classPath, ClassLoader app) {
        super("stein-game", classPath, ClassLoader.getPlatformClassLoader());
        this.app = app;
        for (URL u : classPath) {
            open(u);
        }
    }

    private void open(URL u) {
        try {
            java.io.File f = new java.io.File(u.toURI());
            if (f.isDirectory()) {
                sources.add(new Source(u, null, f));
            } else if (f.isFile()) {
                // Multi-release jars (LWJGL) read for this Java, as URLClassLoader does.
                sources.add(
                        new Source(
                                u,
                                new JarFile(
                                        f,
                                        true,
                                        java.util.zip.ZipFile.OPEN_READ,
                                        JarFile.runtimeVersion()),
                                null));
            }
        } catch (IOException | java.net.URISyntaxException | RuntimeException e) {
            System.out.println(
                    "[loader] class path entry unreadable, skipped: " + u + " (" + e + ")");
        }
    }

    /** Adds a mod's jar (its patched copy) to what this loader sees. */
    public void addJar(URL url) {
        addURL(url);
        open(url);
    }

    /** Sets the mixin transformer (null: no mod brings mixins) and ends the early phase. */
    public void transformer(Transformer t) {
        transformer = t;
        ready = true;
    }

    /** The classes defined before the mixins were ready (dot form). */
    public Set<String> early() {
        return early;
    }

    /** How many classes this loader defined. */
    public int defined() {
        return defined;
    }

    static boolean shared(String name) {
        if (name.startsWith(SYNTHETIC)) {
            return false;
        }
        for (String p : SHARED) {
            if (name.startsWith(p)) {
                return true;
            }
        }
        return false;
    }

    private static boolean platformFirst(String name) {
        for (String p : PLATFORM_FIRST) {
            if (name.startsWith(p)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        synchronized (getClassLoadingLock(name)) {
            Class<?> c = findLoadedClass(name);
            if (c == null) {
                if (name.startsWith("java.")) {
                    c = getParent().loadClass(name);
                } else if (shared(name)) {
                    c = app.loadClass(name);
                } else if (platformFirst(name)) {
                    c = platformOrOwn(name);
                } else {
                    c = own(name);
                    if (c == null) {
                        c = outside(name);
                    }
                }
            }
            if (resolve) {
                resolveClass(c);
            }
            return c;
        }
    }

    private Class<?> platformOrOwn(String name) throws ClassNotFoundException {
        try {
            return getParent().loadClass(name);
        } catch (ClassNotFoundException e) {
            Class<?> c = own(name);
            if (c == null) {
                throw e;
            }
            return c;
        }
    }

    /** A class that is not in any file of this loader: the platform's, or one Mixin generates. */
    private Class<?> outside(String name) throws ClassNotFoundException {
        try {
            return getParent().loadClass(name);
        } catch (ClassNotFoundException e) {
            Transformer t = transformer;
            byte[] made = null;
            if (t != null) {
                try {
                    made = t.transform(name, null);
                } catch (Throwable error) {
                    t.failed(name, error);
                }
            }
            if (made == null) {
                throw e;
            }
            return defineClass(name, made, 0, made.length, (ProtectionDomain) null);
        }
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        Class<?> c = own(name);
        if (c == null) {
            throw new ClassNotFoundException(name);
        }
        return c;
    }

    /** Defines the class from this loader's files, transformed; null when no file has it. */
    private Class<?> own(String name) throws ClassNotFoundException {
        String path = name.replace('.', '/').concat(".class");
        Source from = null;
        byte[] bytes = null;
        try {
            for (Source s : sources) {
                bytes = read(s, path);
                if (bytes != null) {
                    from = s;
                    break;
                }
            }
        } catch (IOException e) {
            throw new ClassNotFoundException(name, e);
        }
        if (from == null) {
            return null;
        }
        definePackageOf(name, from);
        Transformer t = transformer;
        if (t != null) {
            try {
                bytes = t.transform(name, bytes);
            } catch (Throwable error) {
                // D12: a mixin that cannot apply stops its mod, not the game; the class loads as it
                // is in the files.
                t.failed(name, error);
                bytes = read(from, path, name);
            }
        } else if (!ready) {
            early.add(name);
        }
        defined++;
        return defineClass(name, bytes, 0, bytes.length, domain(from.url));
    }

    private static byte[] read(Source s, String path) throws IOException {
        if (s.jar != null) {
            JarEntry e = s.jar.getJarEntry(path);
            if (e == null) {
                return null;
            }
            try (InputStream in = s.jar.getInputStream(e)) {
                return in.readAllBytes();
            }
        }
        java.io.File f = new java.io.File(s.dir, path);
        return f.isFile() ? java.nio.file.Files.readAllBytes(f.toPath()) : null;
    }

    private static byte[] read(Source s, String path, String name) throws ClassNotFoundException {
        try {
            byte[] b = read(s, path);
            if (b == null) {
                throw new ClassNotFoundException(name);
            }
            return b;
        } catch (IOException e) {
            throw new ClassNotFoundException(name, e);
        }
    }

    private void definePackageOf(String name, Source from) {
        int dot = name.lastIndexOf('.');
        if (dot <= 0) {
            return;
        }
        String pkg = name.substring(0, dot);
        if (getDefinedPackage(pkg) != null) {
            return;
        }
        Manifest manifest = from.manifest();
        try {
            if (manifest != null) {
                definePackage(pkg, manifest, from.url);
            } else {
                definePackage(pkg, null, null, null, null, null, null, null);
            }
        } catch (IllegalArgumentException alreadyDefined) {
            // another thread defined it first
        }
    }

    private ProtectionDomain domain(URL jar) {
        return domains.computeIfAbsent(
                jar,
                u ->
                        new ProtectionDomain(
                                new CodeSource(u, (CodeSigner[]) null), null, this, null));
    }

    /** The class file's bytes as the files hold them (before any mixin), or null. */
    public byte[] classBytes(String name) throws IOException {
        String path = name.replace('.', '/').concat(".class");
        for (Source s : sources) {
            byte[] b = read(s, path);
            if (b != null) {
                return b;
            }
        }
        return null;
    }
}
