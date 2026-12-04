/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.mixin;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.launch.platform.container.ContainerHandleVirtual;
import org.spongepowered.asm.launch.platform.container.IContainerHandle;
import org.spongepowered.asm.logging.ILogger;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.IMixinTransformerFactory;
import org.spongepowered.asm.service.IAdviceProvider;
import org.spongepowered.asm.service.IClassBytecodeProvider;
import org.spongepowered.asm.service.IClassProvider;
import org.spongepowered.asm.service.IClassTracker;
import org.spongepowered.asm.service.IFeatureValidator;
import org.spongepowered.asm.service.IMixinAuditTrail;
import org.spongepowered.asm.service.IMixinInternal;
import org.spongepowered.asm.service.ITransformerProvider;
import org.spongepowered.asm.service.MixinServiceAbstract;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Collection;
import java.util.Collections;

/**
 * The Mixin service of the Stein launch: where Mixin reads classes, mixin configurations and
 * refmaps from (the game's class loader, {@link dev.xavier.stein.loader.launch.GameClassLoader}),
 * and how it loads a class.
 */
public final class SteinMixinService extends MixinServiceAbstract
        implements IClassProvider, IClassBytecodeProvider {

    private static volatile MixinSetup setup;

    private static volatile IMixinTransformerFactory factory;

    /** Called by the launch before Mixin starts. */
    static void use(MixinSetup s) {
        setup = s;
    }

    /** The transformer, once Mixin offered its factory. */
    static IMixinTransformer transformer() {
        if (factory == null) {
            throw new IllegalStateException("Mixin did not offer its transformer");
        }
        return factory.createTransformer();
    }

    @Override
    public String getName() {
        return "Stein";
    }

    @Override
    public boolean isValid() {
        return setup != null;
    }

    @Override
    public MixinEnvironment.Phase getInitialPhase() {
        return MixinEnvironment.Phase.PREINIT;
    }

    @Override
    public MixinEnvironment.CompatibilityLevel getMinCompatibilityLevel() {
        return MixinEnvironment.CompatibilityLevel.JAVA_8;
    }

    @Override
    public MixinEnvironment.CompatibilityLevel getMaxCompatibilityLevel() {
        return MixinEnvironment.CompatibilityLevel.JAVA_25;
    }

    @Override
    public void offer(IMixinInternal internal) {
        if (internal instanceof IMixinTransformerFactory f) {
            factory = f;
        }
        super.offer(internal);
    }

    @Override
    protected ILogger createLogger(String name) {
        return new MixinLog(name);
    }

    @Override
    public IClassProvider getClassProvider() {
        return this;
    }

    @Override
    public IClassBytecodeProvider getBytecodeProvider() {
        return this;
    }

    @Override
    public ITransformerProvider getTransformerProvider() {
        return null;
    }

    @Override
    public IClassTracker getClassTracker() {
        return null;
    }

    @Override
    public IMixinAuditTrail getAuditTrail() {
        return null;
    }

    @Override
    public IAdviceProvider getAdviceProvider() {
        return IAdviceProvider.GENERIC;
    }

    @Override
    public IFeatureValidator getFeatureValidator() {
        return IFeatureValidator.ALLOW_ALL;
    }

    @Override
    public Collection<String> getPlatformAgents() {
        return Collections.singletonList(
                "org.spongepowered.asm.launch.platform.MixinPlatformAgentDefault");
    }

    @Override
    public IContainerHandle getPrimaryContainer() {
        return new ContainerHandleVirtual(getName());
    }

    @Override
    public InputStream getResourceAsStream(String name) {
        byte[] config = setup.configBytes(name);
        if (config != null) {
            return new ByteArrayInputStream(config);
        }
        return setup.loader().getResourceAsStream(name);
    }

    // ---- IClassProvider ----

    @Override
    @Deprecated
    public URL[] getClassPath() {
        return new URL[0];
    }

    @Override
    public Class<?> findClass(String name) throws ClassNotFoundException {
        return Class.forName(name.replace('/', '.'), true, setup.loader());
    }

    @Override
    public Class<?> findClass(String name, boolean initialize) throws ClassNotFoundException {
        return Class.forName(name.replace('/', '.'), initialize, setup.loader());
    }

    @Override
    public Class<?> findAgentClass(String name, boolean initialize) throws ClassNotFoundException {
        return Class.forName(
                name.replace('/', '.'), initialize, SteinMixinService.class.getClassLoader());
    }

    // ---- IClassBytecodeProvider ----

    @Override
    public ClassNode getClassNode(String name) throws ClassNotFoundException, IOException {
        return getClassNode(name, true, 0);
    }

    @Override
    public ClassNode getClassNode(String name, boolean runTransformers)
            throws ClassNotFoundException, IOException {
        return getClassNode(name, runTransformers, 0);
    }

    @Override
    public ClassNode getClassNode(String name, boolean runTransformers, int readerFlags)
            throws ClassNotFoundException, IOException {
        String dotted = name.replace('/', '.');
        byte[] bytes = setup.loader().classBytes(dotted);
        if (bytes == null) {
            String path = dotted.replace('.', '/') + ".class";
            try (InputStream in = ClassLoader.getPlatformClassLoader().getResourceAsStream(path)) {
                if (in == null) {
                    throw new ClassNotFoundException(dotted);
                }
                bytes = in.readAllBytes();
            }
        }
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, readerFlags);
        return node;
    }
}
