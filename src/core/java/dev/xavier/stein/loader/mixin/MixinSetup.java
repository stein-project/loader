/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.mixin;

import com.llamalad7.mixinextras.MixinExtrasBootstrap;

import dev.xavier.stein.loader.launch.BootMod;
import dev.xavier.stein.loader.launch.GameClassLoader;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.FabricUtil;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigSource;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.ClassInfo;
import org.spongepowered.asm.mixin.transformer.Config;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.ext.Extensions;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Starts Mixin for the mods that bring mixins, before the first game class loads (D8): reads and
 * checks their configurations ({@link MixinScan}: D10, D11), registers them in priority order
 * (D14), installs the failure guard (D12) and hands the transformer to the game's class loader.
 *
 * <p>With no mod bringing mixins, Mixin does not even start: the game loads exactly as before.
 */
public final class MixinSetup implements HandlerGuard.Owners {

    private static volatile MixinSetup current;

    private final GameClassLoader loader;
    private final List<BootMod> mods;

    /** Mods with mixins that passed the checks, by Guard index. */
    private final List<BootMod> active = new ArrayList<>();

    /** Mixin configuration file -> its mod. */
    private final Map<String, BootMod> configOwner = new HashMap<>();

    /** Mixin package prefix ("pkg.") -> its mod. */
    private final Map<String, BootMod> packageOwner = new HashMap<>();

    /** Mixin package prefix ("pkg.") -> Guard index; longest first. */
    private final Map<String, Integer> packages = new LinkedHashMap<>();

    /** Mixin class (internal name) -> its refmap entries. */
    private final Map<String, Map<String, String>> refmaps = new HashMap<>();

    /** Mod -> the game classes its mixins target (internal names). */
    private final Map<BootMod, List<String>> classTargets = new HashMap<>();

    private IMixinTransformer transformer;

    public MixinSetup(GameClassLoader loader, List<BootMod> mods) {
        this.loader = loader;
        this.mods = mods;
    }

    static MixinSetup current() {
        return current;
    }

    GameClassLoader loader() {
        return loader;
    }

    /**
     * Step 1, before the mods' jars join the class loader: refuses the mods whose mixins can never
     * work (D10, D11) or whose configuration is unreadable.
     */
    public void check() {
        try {
            checkMods();
        } catch (RuntimeException | Error e) {
            // Whatever went wrong here, the game still starts; the mods with mixins stay out.
            System.out.println("[loader] mixin check failed: " + e);
            for (BootMod m : mods) {
                if (!m.mixins.isEmpty() && !m.failed()) {
                    m.fail("steinloader.fail.mixinConfig", String.valueOf(m.mixins), e.toString());
                }
            }
            active.clear();
        }
        failDependents();
    }

    private void checkMods() {
        RewrittenTargets table = null;
        Map<String, BootMod> files = new HashMap<>();
        for (BootMod m : mods) {
            if (m.mixins.isEmpty() || m.failed()) {
                continue;
            }
            if (table == null) {
                table = RewrittenTargets.read(loader);
            }
            for (String f : m.mixins) {
                BootMod other = files.putIfAbsent(f, m);
                if (other != null) {
                    m.fail("steinloader.fail.mixinConfig", f, "the same file as " + other.id);
                }
            }
            if (m.failed()) {
                continue;
            }
            MixinScan.Result r = MixinScan.scan(m.jar, m.mixins, table);
            if (r.failureKey != null) {
                m.fail(r.failureKey, r.failureArgs);
                System.out.println(
                        "[loader] "
                                + m.id
                                + " left out: "
                                + r.failureKey
                                + " "
                                + java.util.Arrays.toString(r.failureArgs));
                continue;
            }
            String clash = packageClash(r.configs);
            if (clash != null) {
                m.fail("steinloader.fail.mixinConfig", String.valueOf(m.mixins), clash);
                System.out.println("[loader] " + m.id + " left out: " + clash);
                continue;
            }
            for (MixinScan.Config c : r.configs) {
                configOwner.put(c.file(), m);
                refmaps.putAll(c.refmap());
                packageOwner.put(c.pkg() + ".", m);
            }
            classTargets.put(m, r.classTargets);
            active.add(m);
        }
    }

    /** A mixin package of another mod that overlaps one of these, as a reason; or null. */
    private String packageClash(List<MixinScan.Config> configs) {
        for (MixinScan.Config c : configs) {
            String p = c.pkg() + ".";
            for (Map.Entry<String, BootMod> e : packageOwner.entrySet()) {
                if (p.startsWith(e.getKey()) || e.getKey().startsWith(p)) {
                    return "its mixin package " + c.pkg() + " overlaps one of " + e.getValue().id;
                }
            }
        }
        return null;
    }

    /** A mod that depends on a refused one is refused too, with the reason (cascading). */
    private void failDependents() {
        boolean changed = true;
        while (changed) {
            changed = false;
            for (BootMod m : mods) {
                if (m.failed()) {
                    continue;
                }
                for (String dep : m.depends) {
                    BootMod d = byId(dep);
                    if (d != null && d.failed()) {
                        m.fail("steinloader.fail.dependency", dep);
                        active.remove(m);
                        System.out.println(
                                "[loader] " + m.id + " left out: depends on " + dep + ", refused");
                        changed = true;
                        break;
                    }
                }
            }
        }
    }

    private BootMod byId(String id) {
        for (BootMod m : mods) {
            if (m.id.equals(id)) {
                return m;
            }
        }
        return null;
    }

    /**
     * Step 2, with the mods' jars in the class loader: starts Mixin with their configurations and
     * gives the game's class loader the transformer.
     */
    public void start() throws ReflectiveOperationException {
        if (active.isEmpty()) {
            loader.transformer(null);
            return;
        }
        // The mods come in start order (D14: priority, then dependencies, then id); Mixin orders
        // the mixins by the priority each configuration gets (configBytes).
        String[] ids = new String[active.size()];
        for (int i = 0; i < ids.length; i++) {
            active.get(i).index = i;
            ids[i] = active.get(i).id;
        }
        Guard.init(ids);
        packageOwner.keySet().stream()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .forEach(p -> packages.put(p, packageOwner.get(p).index));

        current = this;
        SteinMixinService.use(this);
        System.setProperty("mixin.bootstrapService", SteinMixinBootstrap.class.getName());
        System.setProperty("mixin.service", SteinMixinService.class.getName());
        MixinBootstrap.init();
        MixinEnvironment.getDefaultEnvironment().setSide(MixinEnvironment.Side.CLIENT);
        Mixins.registerErrorHandlerClass(MixinErrors.class.getName());
        for (BootMod m : active) {
            IMixinConfigSource source = new Source(m.id);
            for (String f : m.mixins) {
                try {
                    Mixins.addConfiguration(f, source);
                } catch (RuntimeException | Error e) {
                    // an unreadable configuration (an unknown compatibility level...): only this
                    // mod stays out
                    System.out.println(
                            "[loader] " + m.id + ": mixin configuration " + f + ": " + e);
                    m.fail("steinloader.fail.mixinConfig", f, String.valueOf(e.getMessage()));
                    Guard.refuse(m.index);
                    break;
                }
            }
        }
        // Mixin skips some configurations without an error (an unsupported minVersion...): a mod
        // whose configuration did not register must not run as if it had its mixins.
        java.util.Set<String> registered = new java.util.HashSet<>();
        for (Config c : Mixins.getConfigs()) {
            registered.add(c.getName());
        }
        for (BootMod m : active) {
            for (String f : m.mixins) {
                if (!m.failed() && !registered.contains(f)) {
                    System.out.println(
                            "[loader] "
                                    + m.id
                                    + ": mixin configuration "
                                    + f
                                    + " was not registered by Mixin");
                    m.fail("steinloader.fail.mixinConfig", f, "not registered by Mixin");
                    Guard.refuse(m.index);
                }
            }
        }
        for (Config c : Mixins.getConfigs()) {
            BootMod owner = configOwner.get(c.getName());
            if (owner != null) {
                c.getConfig().decorate(FabricUtil.KEY_MOD_ID, owner.id);
                c.getConfig()
                        .decorate(FabricUtil.KEY_COMPATIBILITY, FabricUtil.COMPATIBILITY_LATEST);
            }
        }
        Method phase =
                MixinEnvironment.class.getDeclaredMethod("gotoPhase", MixinEnvironment.Phase.class);
        phase.setAccessible(true);
        phase.invoke(null, MixinEnvironment.Phase.INIT);
        phase.invoke(null, MixinEnvironment.Phase.DEFAULT);
        transformer = SteinMixinService.transformer();
        // MixinExtras registers its injectors and its extension on the transformer, which must
        // exist; the configurations are only prepared on the first class, after this.
        MixinExtrasBootstrap.init();
        // Last: the guard wraps the handlers after every other extension has run.
        ((Extensions) transformer.getExtensions()).add(new HandlerGuard(this));
        MixinEnvironment env = MixinEnvironment.getCurrentEnvironment();
        IMixinTransformer t = transformer;
        loader.transformer(
                new GameClassLoader.Transformer() {
                    @Override
                    public byte[] transform(String name, byte[] bytes) {
                        return bytes == null
                                ? t.generateClass(env, name)
                                : t.transformClassBytes(name, name, bytes);
                    }

                    @Override
                    public void failed(String name, Throwable error) {
                        transformFailed(name, error);
                    }
                });
        checkEarly();
    }

    /**
     * Transforming a class threw (D12): it loads untransformed and every mod whose mixins target it
     * stops for good.
     */
    private void transformFailed(String name, Throwable error) {
        String internal = name.replace('.', '/');
        boolean any = false;
        for (Map.Entry<BootMod, List<String>> e : classTargets.entrySet()) {
            BootMod m = e.getKey();
            if (m.index >= 0 && e.getValue().contains(internal)) {
                any = true;
                if (!m.failed()) {
                    m.fail("steinloader.fail.mixin", name, String.valueOf(error));
                }
                Guard.fail(error, m.index);
            }
        }
        if (!any) {
            System.out.println(
                    "[loader] transforming " + name + " failed (no mod targets it): " + error);
            error.printStackTrace(System.out);
        }
    }

    /** A mixin into a class that loaded before Mixin was ready would never apply: say so. */
    private void checkEarly() {
        for (Map.Entry<BootMod, List<String>> e : classTargets.entrySet()) {
            for (String t : e.getValue()) {
                if (loader.early().contains(t.replace('/', '.'))) {
                    System.out.println(
                            "[loader] "
                                    + e.getKey().id
                                    + ": "
                                    + t
                                    + " loaded before the mixins were ready; its mixins into it"
                                    + " will not apply");
                }
            }
        }
        if (MixinLog.DEBUG) {
            System.out.println("[loader] loaded before the mixins: " + loader.early());
        }
    }

    /** The Guard index of the mod a mixin class (dot form) belongs to, or -1. */
    @Override
    public int modIndexOf(String mixinClass) {
        for (Map.Entry<String, Integer> e : packages.entrySet()) {
            if (mixinClass.startsWith(e.getKey())) {
                return e.getValue();
            }
        }
        return -1;
    }

    /** The mixin classes read for {@link #injector} (internal name -> class, without code). */
    private final Map<String, ClassNode> mixinClasses =
            new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public AnnotationNode injector(String mixinClass, MethodNode handler) {
        String internal = mixinClass.replace('.', '/');
        ClassNode cn =
                mixinClasses.computeIfAbsent(
                        internal,
                        k -> {
                            ClassNode n = new ClassNode();
                            try {
                                byte[] b = loader.classBytes(mixinClass);
                                if (b != null) {
                                    new ClassReader(b).accept(n, ClassReader.SKIP_CODE);
                                }
                            } catch (java.io.IOException | RuntimeException e) {
                                // unknown: no annotation
                            }
                            return n;
                        });
        if (cn.methods == null) {
            return null;
        }
        // Merged names are prefix$id$[modid$]name: the mixin's method is the one whose name ends
        // the merged one (the same descriptor first, the longest name when several fit).
        MethodNode best = null;
        for (MethodNode m : cn.methods) {
            if (!handler.name.endsWith("$" + m.name)) {
                continue;
            }
            if (best == null
                    || (m.desc.equals(handler.desc) && !best.desc.equals(handler.desc))
                    || (m.desc.equals(handler.desc) == best.desc.equals(handler.desc)
                            && m.name.length() > best.name.length())) {
                best = m;
            }
        }
        if (best == null) {
            return null;
        }
        for (AnnotationNode a : MixinScan.annotations(best)) {
            if (MixinScan.isInjector(a.desc)) {
                return a;
            }
        }
        return null;
    }

    /** The original a {@code @Redirect} replaced, through the mixin's refmap. */
    @Override
    public MixinScan.Redirected redirectTarget(String mixinClass, AnnotationNode redirect) {
        Map<String, String> refs = refmaps.getOrDefault(mixinClass.replace('.', '/'), Map.of());
        return "Lorg/spongepowered/asm/mixin/injection/Redirect;".equals(redirect.desc)
                ? MixinScan.redirected(redirect, refs)
                : null;
    }

    @Override
    public Boolean isStatic(String owner, String name, String desc, boolean field) {
        try {
            ClassInfo info = ClassInfo.forName(owner);
            if (info == null) {
                return null;
            }
            if (field) {
                ClassInfo.Field f =
                        info.findFieldInHierarchy(
                                name,
                                desc,
                                ClassInfo.SearchType.ALL_CLASSES,
                                ClassInfo.Traversal.ALL,
                                ClassInfo.INCLUDE_ALL);
                return f == null ? null : f.isStatic();
            }
            ClassInfo.Method m =
                    info.findMethodInHierarchy(
                            name,
                            desc,
                            ClassInfo.SearchType.ALL_CLASSES,
                            ClassInfo.Traversal.ALL,
                            ClassInfo.INCLUDE_ALL);
            return m == null ? null : m.isStatic();
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public boolean isInterface(String owner) {
        try {
            ClassInfo info = ClassInfo.forName(owner);
            return info != null && info.isInterface();
        } catch (RuntimeException e) {
            return false; // unknown owner: a class call is the usual case
        }
    }

    /**
     * The mixin configuration with the mod's priority (D14) where the file does not set one: Mixin
     * reads it through the service. Null for any other file.
     */
    byte[] configBytes(String name) {
        BootMod m = configOwner.get(name);
        if (m == null) {
            return null;
        }
        try (InputStream in = loader.getResourceAsStream(name)) {
            if (in == null) {
                return null;
            }
            Object o = Json.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            if (!(o instanceof Map<?, ?> raw)) {
                return null;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> config = (Map<String, Object>) raw;
            config.putIfAbsent("priority", (double) m.priority);
            config.putIfAbsent("mixinPriority", (double) m.priority);
            return Json.write(config).getBytes(StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /**
     * A configuration of a mod failed to prepare or apply: the mod stops (its handlers off, failed
     * in the list). False when the configuration is not a mod's.
     */
    boolean failConfig(String config, IMixinInfo mixin, String target, Throwable th) {
        BootMod m = configOwner.get(config);
        if (m == null) {
            return false;
        }
        String what = mixin == null ? config : mixin.getName();
        System.out.println(
                "[loader] mixin "
                        + what
                        + " of "
                        + m.id
                        + (target == null ? "" : " into " + target)
                        + " failed: "
                        + th);
        if (!m.failed()) {
            m.fail("steinloader.fail.mixin", what, String.valueOf(th.getMessage()));
        }
        if (m.index >= 0) {
            Guard.fail(th, m.index);
        }
        return true;
    }

    /** Where a configuration came from: the mod's id. */
    private record Source(String id) implements IMixinConfigSource {
        @Override
        public String getId() {
            return id;
        }

        @Override
        public String getDescription() {
            return "Stein mod " + id;
        }
    }
}
