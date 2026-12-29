/*
 * Copyright (c) 2026 GeyserMC. http://geysermc.org
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 *
 * @author GeyserMC
 * @link https://github.com/GeyserMC/Geyser
 */

package org.geysermc.geyser.entity.display;

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.geysermc.geyser.item.Items;
import org.geysermc.geyser.item.type.CrossbowItem;
import org.geysermc.geyser.item.type.FishingRodItem;
import org.geysermc.geyser.item.type.Item;
import org.geysermc.geyser.item.type.PlayerHeadItem;
import org.geysermc.geyser.item.type.ShieldItem;
import org.geysermc.geyser.registry.type.ItemMapping;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.mcprotocollib.protocol.data.game.item.ItemStack;
import org.geysermc.mcprotocollib.protocol.data.game.item.component.DataComponentTypes;
import org.geysermc.mcprotocollib.protocol.data.game.item.component.DataComponents;

/**
 * Classifies how Bedrock's {@code rightitem} renderer grips an equipped item so
 * {@code geyser:display}'s {@code neut_*} bones can neutralize the implicit hand transform.
 * Ordinal IDs match {@code q.property('geyser:item_pose')} in {@code GeyserIntegratedPack}.
 */
public enum DisplayItemPose {
    BLOCK(0),
    FLAT_ITEM(1),
    HAND_EQUIPPED(2),
    ATTACHABLE_3D(3);

    public static final DisplayItemPose[] VALUES = values();

    private final int id;

    DisplayItemPose(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    /**
     * Items whose Java display transforms or Bedrock attachable animations require
     * specialized context offsets beyond the standard block/generated/handheld models.
     */
    public enum SpecialItem {
        NONE,
        SHIELD,
        TRIDENT,
        CROSSBOW,
        SKULL
    }

    public static DisplayItemPose classify(
            @Nullable GeyserSession session,
            @Nullable ItemStack stack,
            @Nullable ItemMapping mapping,
            @Nullable ItemData translatedItem
    ) {
        if (translatedItem != null && translatedItem.getBlockDefinition() != null) {
            return BLOCK;
        }
        if (mapping == null || mapping == ItemMapping.AIR) {
            return FLAT_ITEM;
        }

        Item javaItem = mapping.getJavaItem();
        if (mapping.isBlock() || isSkullItem(javaItem)) {
            return BLOCK;
        }
        if (javaItem instanceof ShieldItem
                || javaItem instanceof CrossbowItem
                || javaItem == Items.TRIDENT
                || javaItem == Items.SPYGLASS) {
            return ATTACHABLE_3D;
        }
        if (isHandEquipped(session, stack, javaItem)) {
            return HAND_EQUIPPED;
        }
        return FLAT_ITEM;
    }

    public static SpecialItem classifySpecialItem(@Nullable ItemMapping mapping) {
        if (mapping == null || mapping == ItemMapping.AIR) {
            return SpecialItem.NONE;
        }
        Item javaItem = mapping.getJavaItem();
        if (javaItem == Items.SHIELD) {
            return SpecialItem.SHIELD;
        }
        if (javaItem == Items.TRIDENT) {
            return SpecialItem.TRIDENT;
        }
        if (javaItem instanceof CrossbowItem) {
            return SpecialItem.CROSSBOW;
        }
        if (isSkullItem(javaItem)) {
            return SpecialItem.SKULL;
        }
        return SpecialItem.NONE;
    }

    private static boolean isSkullItem(Item javaItem) {
        return javaItem instanceof PlayerHeadItem
                || javaItem == Items.SKELETON_SKULL
                || javaItem == Items.WITHER_SKELETON_SKULL
                || javaItem == Items.ZOMBIE_HEAD
                || javaItem == Items.CREEPER_HEAD
                || javaItem == Items.DRAGON_HEAD
                || javaItem == Items.PIGLIN_HEAD;
    }

    private static boolean isHandEquipped(@Nullable GeyserSession session, @Nullable ItemStack stack, Item javaItem) {
        if (javaItem instanceof FishingRodItem
                || javaItem == Items.BOW
                || javaItem == Items.STICK
                || javaItem == Items.DEBUG_STICK
                || javaItem == Items.CARROT_ON_A_STICK
                || javaItem == Items.WARPED_FUNGUS_ON_A_STICK
                || javaItem == Items.BLAZE_ROD
                || javaItem == Items.BREEZE_ROD
                || javaItem == Items.BONE
                || javaItem == Items.MACE
                || javaItem == Items.BRUSH) {
            return true;
        }
        String path = javaItem.javaKey().value();
        if (path.endsWith("_sword")
                || path.endsWith("_pickaxe")
                || path.endsWith("_axe")
                || path.endsWith("_shovel")
                || path.endsWith("_hoe")
                || path.endsWith("_spear")) {
            return true;
        }
        if (session != null && stack != null) {
            DataComponents components = javaItem.gatherComponents(session.getComponentCache(), stack.getDataComponentsPatch());
            if (components.contains(DataComponentTypes.TOOL)
                    || components.contains(DataComponentTypes.WEAPON)
                    || components.contains(DataComponentTypes.KINETIC_WEAPON)
                    || components.contains(DataComponentTypes.PIERCING_WEAPON)) {
                return true;
            }
        }
        return false;
    }
}
