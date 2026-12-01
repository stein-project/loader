/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.drawtest;

import dev.xavier.stein.loader.api.WorldRender;
import dev.xavier.stein.loader.api.draw.BlockHighlight;
import dev.xavier.stein.loader.api.draw.BlockModelRule;
import dev.xavier.stein.loader.api.draw.EntityAppearance;
import dev.xavier.stein.loader.api.draw.FogParams;
import dev.xavier.stein.loader.api.draw.ItemAppearance;
import dev.xavier.stein.loader.api.draw.NameLabelDecor;
import dev.xavier.stein.loader.api.draw.NameLabelStyle;
import dev.xavier.stein.loader.api.draw.SkyColor;
import dev.xavier.stein.loader.api.draw.WorldDraw;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;

/**
 * Every drawing description at once, visibly: players cycle through ghost, tint, hidden armor and
 * held item, outline and a bigger scale (by entity id); mobs get a red tint or a smaller scale;
 * player labels get a style, a mark before the name and a health line; dropped items are tinted and
 * a diamond sword in a slot always glints; each world layer draws a marker; the fog starts nearer
 * and is purple, the sky is dark blue, the block highlight is a thick red line; and tall grass is
 * left out of the terrain.
 *
 * <p>The providers count their calls: {@link #report} gives them per frame.
 */
final class DrawScenes {

    private static final NameLabelStyle ALLY =
            NameLabelStyle.VANILLA
                    .withBackground(true, 0x6000A040)
                    .withCornerRadius(3)
                    .withShadow(true);

    private static final NameLabelStyle MOB =
            NameLabelStyle.VANILLA.withBackground(true, 0x60A00000).withScale(1.3F);

    private static final String MARK = "§a+";

    /** "20 hp", made once per value: the label provider hands out the same Strings. */
    private static final String[] HEALTH = new String[41];

    static {
        for (int i = 0; i < HEALTH.length; i++) {
            HEALTH[i] = "§c" + i + " hp";
        }
    }

    private static long entityCalls;
    private static long labelCalls;
    private static long itemCalls;
    private static long frameCalls;
    private static long drawn;

    private DrawScenes() {}

    static void register() {
        EntityAppearance.register(DrawScenes::appearance);
        NameLabelDecor.register(DrawScenes::label);
        ItemAppearance.register(
                (stack, out) -> {
                    itemCalls++;
                    if (out.context() == ItemAppearance.Context.GROUND) {
                        out.tint(0xFF8080);
                    } else if (out.context() == ItemAppearance.Context.GUI
                            && stack.getItem() == Items.diamond_sword) {
                        out.glint(ItemAppearance.Glint.ON);
                    }
                });
        WorldDraw.register(WorldDraw.Layer.AFTER_SKY, pt -> marker(0, 0xFF3030FF));
        WorldDraw.register(WorldDraw.Layer.AFTER_OPAQUE, pt -> marker(1, 0xFF30FF30));
        WorldDraw.register(
                WorldDraw.Layer.AFTER_ENTITIES,
                pt -> {
                    drawn += WorldRender.drawnEntities();
                    marker(2, 0xFFFF3030);
                });
        WorldDraw.register(WorldDraw.Layer.AFTER_TRANSLUCENT, pt -> marker(3, 0xFFFFFF30));
        WorldDraw.register(WorldDraw.Layer.LAST, pt -> marker(4, 0xFFFF30FF));
        WorldDraw.register(
                WorldDraw.Layer.HAND,
                pt -> {
                    frameCalls++;
                    WorldRender.line(-0.2, -0.3, -1, 0.2, -0.3, -1, 0.01, 0xFF30FFFF);
                });
        FogParams.register(out -> out.start(out.end() * 0.4F).color(0x8060A0));
        SkyColor.register(out -> out.color(0x305080));
        BlockHighlight.register(out -> out.color(0xC0FF3030).width(4));
        BlockModelRule.forBlock(Blocks.tallgrass).hidden().register();
    }

    private static void appearance(Entity e, EntityAppearance out) {
        entityCalls++;
        int id = e.getEntityId();
        if (e instanceof EntityPlayer) {
            if (e == Minecraft.getMinecraft().thePlayer) {
                return;
            }
            switch (id % 5) {
                case 0 -> out.ghost(0.25F);
                case 1 -> out.tint(0x8000FF00);
                case 2 -> out.hide(EntityAppearance.ARMOR | EntityAppearance.HELD_ITEM);
                case 3 -> out.outline(0xFFFFFF00);
                default -> out.scale(1.3F);
            }
        } else if (e instanceof EntityLiving) {
            switch (id % 3) {
                case 0 -> out.tint(0x80FF0000);
                case 1 -> out.scale(0.6F);
                default -> {}
            }
        }
    }

    private static void label(Entity e, NameLabelDecor out) {
        labelCalls++;
        if (e instanceof EntityPlayer) {
            int hp = (int) Math.min(40, Math.max(0, ((EntityLivingBase) e).getHealth()));
            out.style(ALLY).before(MARK).secondLine(HEALTH[hp]);
        } else if (e instanceof EntityLiving) {
            out.style(MOB).after(MARK);
        }
    }

    /** A small block outline above the camera player, one block apart per layer. */
    private static void marker(int layer, int argb) {
        Entity v = Minecraft.getMinecraft().getRenderViewEntity();
        if (v == null) {
            return;
        }
        int x = (int) Math.floor(v.posX) + layer - 2;
        int y = (int) Math.floor(v.posY) + 3;
        int z = (int) Math.floor(v.posZ) + 3;
        WorldRender.blockOutline(x, y, z, 0.04, argb);
    }

    /** The calls per frame since the last report (and resets the counts). */
    static String report(double frames) {
        String s =
                String.format(
                        " | looks %.1f labels %.1f items %.1f drawn %.1f hand %.0f",
                        entityCalls / frames,
                        labelCalls / frames,
                        itemCalls / frames,
                        drawn / frames,
                        (double) frameCalls);
        entityCalls = 0;
        labelCalls = 0;
        itemCalls = 0;
        frameCalls = 0;
        drawn = 0;
        return s;
    }
}
