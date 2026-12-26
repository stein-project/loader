/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader;

import net.minecraft.client.resources.FileResourcePack;
import net.minecraft.client.resources.FolderResourcePack;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.data.IMetadataSection;
import net.minecraft.client.resources.data.IMetadataSerializer;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/**
 * A mod's textures and texts as a default resource pack.
 *
 * <p>pack.mcmeta describes a pack the player picks from the list; a mod does not need one, and most
 * have none. The game reads it from every pack on each reload, looking for extra languages, and
 * wrote a warning per mod: here a missing file means no metadata. One that is there but broken
 * still warns.
 */
final class ModResources {

    private ModResources() {}

    static IResourcePack pack(File mod) {
        return mod.isDirectory() ? new Folder(mod) : new Jar(mod);
    }

    private static final class Jar extends FileResourcePack {
        Jar(File file) {
            super(file);
        }

        @Override
        public <T extends IMetadataSection> T getPackMetadata(
                IMetadataSerializer serializer, String section) throws IOException {
            try {
                return super.getPackMetadata(serializer, section);
            } catch (FileNotFoundException e) {
                return null;
            }
        }
    }

    private static final class Folder extends FolderResourcePack {
        Folder(File folder) {
            super(folder);
        }

        @Override
        public <T extends IMetadataSection> T getPackMetadata(
                IMetadataSerializer serializer, String section) throws IOException {
            try {
                return super.getPackMetadata(serializer, section);
            } catch (FileNotFoundException e) {
                return null;
            }
        }
    }
}
