/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.mixin;

import org.spongepowered.asm.service.IGlobalPropertyService;
import org.spongepowered.asm.service.IPropertyKey;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Mixin's global properties: a map in this process, since there is no launcher blackboard. */
public final class SteinGlobalProperties implements IGlobalPropertyService {

    /** A property name. */
    private record Key(String name) implements IPropertyKey {}

    private final Map<String, Object> values = new ConcurrentHashMap<>();

    @Override
    public IPropertyKey resolveKey(String name) {
        return new Key(name);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getProperty(IPropertyKey key) {
        return (T) values.get(((Key) key).name());
    }

    @Override
    public void setProperty(IPropertyKey key, Object value) {
        if (value == null) {
            values.remove(((Key) key).name());
        } else {
            values.put(((Key) key).name(), value);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getProperty(IPropertyKey key, T defaultValue) {
        Object v = values.get(((Key) key).name());
        return v == null ? defaultValue : (T) v;
    }

    @Override
    public String getPropertyString(IPropertyKey key, String defaultValue) {
        Object v = values.get(((Key) key).name());
        return v == null ? defaultValue : v.toString();
    }
}
