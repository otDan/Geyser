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
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.protocol.bedrock.data.definitions.ItemDefinition;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.geysermc.geyser.item.Items;
import org.geysermc.geyser.item.type.BannerItem;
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

import java.util.Set;

/**
 * Classifies how Bedrock's {@code rightitem} renderer grips an equipped item so
 * {@code geyser:display}'s {@code animation.geyser.display.hand} keyframe table can neutralize
 * the implicit hand transform.
 * <p>
 * IDs match keyframes {@code 0.0..12.0} in {@code GeyserIntegratedPack}'s
 * {@code animations/display.animation.json}.
 */
public enum DisplayItemPose {
    FLAT_ITEM(0),
    HAND_EQUIPPED(1),
    BLOCK(2),
    ARROW(3),
    PLAYER_HEAD(4),
    POINTED_DRIPSTONE(5),
    DECORATED_POT(6),
    CROSSBOW(7),
    SHIELD(8),
    TRIDENT(9),
    SPEAR(10),
    BANNER(11),
    ATTACHABLE_3D(12);

    public static final DisplayItemPose[] VALUES = values();

    private final int id;

    DisplayItemPose(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    /**
     * Vanilla blocks that carry a Bedrock {@code BlockDefinition} yet are rendered by Bedrock's
     * {@code rightitem} renderer as 2D flat sprites rather than 3D block cubes.
     */
    private static final Set<String> FLAT_BLOCK_ITEMS = Set.of(
            "allium", "amethyst_cluster", "azure_bluet", "bamboo", "barrier", "bell",
            "blue_orchid", "brown_mushroom", "bush", "cactus_flower", "candle", "cobweb",
            "copper_lantern", "cornflower", "crimson_roots", "dandelion", "dead_bush",
            "fern", "firefly_bush", "frogspawn", "glow_lichen", "golden_dandelion",
            "hanging_roots", "ladder", "lantern", "large_fern", "leaf_litter", "lever",
            "light", "lilac", "lily_of_the_valley", "lily_pad", "mangrove_propagule",
            "oxeye_daisy", "pale_hanging_moss", "peony", "pink_petals", "pitcher_plant",
            "poppy", "rail", "red_mushroom", "resin_clump", "rose_bush", "sculk_vein",
            "sea_pickle", "seagrass", "sniffer_egg", "soul_lantern", "sunflower", "torch",
            "torchflower", "tripwire_hook", "turtle_egg", "vine", "warped_roots",
            "wildflowers", "wither_rose"
    );

    /**
     * Items whose Java {@code ItemTransform} display definitions differ from the generic
     * {@code block/block}, {@code item/generated}, or {@code item/handheld} templates.
     */
    public enum SpecialItem {
        NONE,
        SHIELD,
        TRIDENT,
        CROSSBOW,
        SPEAR,
        SKULL,
        DRAGON_HEAD,
        BANNER,
        DECORATED_POT,
        POINTED_DRIPSTONE,
        BOW,
        SPYGLASS
    }

    public static DisplayItemPose classify(
            @Nullable GeyserSession session,
            @Nullable ItemStack stack,
            @Nullable ItemMapping mapping,
            @Nullable ItemData translatedItem
    ) {
        Item javaItem = mapping != null && mapping != ItemMapping.AIR ? mapping.getJavaItem() : null;

        if (translatedItem != null && translatedItem.getDefinition() != null) {
            DisplayItemPose customPose = classifyCustomItem(javaItem, translatedItem.getDefinition());
            if (customPose != null) {
                return customPose;
            }
        }
        if (javaItem == null) {
            return translatedItem != null && translatedItem.getBlockDefinition() != null ? BLOCK : FLAT_ITEM;
        }

        // Check special Bedrock rightitem grips before the generic block check because items
        // such as skulls, decorated_pot, and pointed_dripstone carry a Bedrock BlockDefinition
        // while using dedicated hand transforms.
        if (isSkullItem(javaItem)) {
            return PLAYER_HEAD;
        }
        if (javaItem == Items.DECORATED_POT) {
            return DECORATED_POT;
        }
        if (javaItem instanceof ShieldItem) {
            return SHIELD;
        }
        if (javaItem == Items.TRIDENT) {
            return TRIDENT;
        }
        if (javaItem instanceof CrossbowItem) {
            return CROSSBOW;
        }
        String path = javaItem.javaKey().value();
        if (path.endsWith("_spear")) {
            return SPEAR;
        }
        if (javaItem instanceof BannerItem || path.endsWith("_banner")) {
            return BANNER;
        }
        if (javaItem == Items.POINTED_DRIPSTONE || javaItem == Items.SULFUR_SPIKE) {
            return POINTED_DRIPSTONE;
        }
        if (javaItem == Items.SPECTRAL_ARROW || javaItem == Items.TIPPED_ARROW) {
            return ARROW;
        }
        if (javaItem == Items.SPYGLASS) {
            return ATTACHABLE_3D;
        }
        if (isFlatBlockItem(path)) {
            return FLAT_ITEM;
        }
        if ((translatedItem != null && translatedItem.getBlockDefinition() != null) || mapping.isBlock()) {
            return BLOCK;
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
        if (javaItem instanceof ShieldItem) {
            return SpecialItem.SHIELD;
        }
        if (javaItem == Items.TRIDENT) {
            return SpecialItem.TRIDENT;
        }
        if (javaItem instanceof CrossbowItem) {
            return SpecialItem.CROSSBOW;
        }
        String path = javaItem.javaKey().value();
        if (path.endsWith("_spear")) {
            return SpecialItem.SPEAR;
        }
        if (javaItem == Items.DRAGON_HEAD) {
            return SpecialItem.DRAGON_HEAD;
        }
        if (isSkullItem(javaItem)) {
            return SpecialItem.SKULL;
        }
        if (javaItem instanceof BannerItem || path.endsWith("_banner")) {
            return SpecialItem.BANNER;
        }
        if (javaItem == Items.DECORATED_POT) {
            return SpecialItem.DECORATED_POT;
        }
        if (javaItem == Items.POINTED_DRIPSTONE || javaItem == Items.SULFUR_SPIKE) {
            return SpecialItem.POINTED_DRIPSTONE;
        }
        if (javaItem == Items.BOW) {
            return SpecialItem.BOW;
        }
        if (javaItem == Items.SPYGLASS) {
            return SpecialItem.SPYGLASS;
        }
        return SpecialItem.NONE;
    }

    private static boolean isFlatBlockItem(String path) {
        return FLAT_BLOCK_ITEMS.contains(path)
                || path.endsWith("_sapling")
                || path.endsWith("_rail")
                || path.endsWith("_candle")
                || path.endsWith("_bars")
                || path.endsWith("_chain")
                || path.endsWith("_copper_lantern")
                || path.endsWith("_torch")
                || path.endsWith("_coral")
                || path.endsWith("_coral_fan")
                || path.endsWith("_tulip")
                || path.endsWith("_fungus")
                || path.endsWith("_vines")
                || path.endsWith("_grass")
                || path.endsWith("_amethyst_bud")
                || path.endsWith("_eyeblossom");
    }

    private static @Nullable DisplayItemPose classifyCustomItem(@Nullable Item javaItem, ItemDefinition definition) {
        if (!definition.isComponentBased() || definition.getComponentData() == null) {
            return null;
        }
        NbtMap components = definition.getComponentData().getCompound("components");
        if (components == null || components.isEmpty()) {
            return null;
        }
        NbtMap properties = components.getCompound("item_properties");
        if (components.containsKey("minecraft:block_placer")
                && (properties == null || !properties.containsKey("minecraft:icon"))) {
            return javaItem != null && isSkullItem(javaItem) ? PLAYER_HEAD : BLOCK;
        }
        if (properties != null && properties.containsKey("hand_equipped")) {
            return properties.getBoolean("hand_equipped") ? HAND_EQUIPPED : FLAT_ITEM;
        }
        return null;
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
                || path.endsWith("_hoe")) {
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
