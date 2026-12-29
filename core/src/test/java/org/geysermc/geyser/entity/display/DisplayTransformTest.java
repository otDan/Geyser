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

import org.cloudburstmc.math.imaginary.Quaternionf;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.definitions.BlockDefinition;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.geysermc.geyser.item.Items;
import org.geysermc.geyser.item.type.Item;
import org.geysermc.geyser.registry.type.ItemMapping;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class DisplayTransformTest {

    @Test
    void poseAndSpecialItemClassificationCoversAllTwelveBedrockGrips() {
        ItemData blockItemData = ItemData.builder().blockDefinition(mock(BlockDefinition.class)).count(1).build();

        assertEquals(DisplayItemPose.FLAT_ITEM, DisplayItemPose.classify(null, null, ItemMapping.AIR, ItemData.AIR));
        assertEquals(DisplayItemPose.BLOCK, DisplayItemPose.classify(null, null, ItemMapping.AIR, blockItemData));
        assertEquals(DisplayItemPose.PLAYER_HEAD, DisplayItemPose.classify(null, null, mapping(Items.PLAYER_HEAD, true), blockItemData));
        assertEquals(DisplayItemPose.PLAYER_HEAD, DisplayItemPose.classify(null, null, mapping(Items.CREEPER_HEAD, true), blockItemData));
        assertEquals(DisplayItemPose.PLAYER_HEAD, DisplayItemPose.classify(null, null, mapping(Items.DRAGON_HEAD, true), blockItemData));
        assertEquals(DisplayItemPose.SHIELD, DisplayItemPose.classify(null, null, mapping(Items.SHIELD, false), ItemData.AIR));
        assertEquals(DisplayItemPose.TRIDENT, DisplayItemPose.classify(null, null, mapping(Items.TRIDENT, false), ItemData.AIR));
        assertEquals(DisplayItemPose.CROSSBOW, DisplayItemPose.classify(null, null, mapping(Items.CROSSBOW, false), ItemData.AIR));
        assertEquals(DisplayItemPose.SPEAR, DisplayItemPose.classify(null, null, mapping(Items.DIAMOND_SPEAR, false), ItemData.AIR));
        // Special Bedrock block-items must keep their dedicated hand poses even when carrying a BlockDefinition.
        assertEquals(DisplayItemPose.DECORATED_POT, DisplayItemPose.classify(null, null, mapping(Items.DECORATED_POT, true), blockItemData));
        assertEquals(DisplayItemPose.POINTED_DRIPSTONE, DisplayItemPose.classify(null, null, mapping(Items.POINTED_DRIPSTONE, true), blockItemData));
        assertEquals(DisplayItemPose.ARROW, DisplayItemPose.classify(null, null, mapping(Items.SPECTRAL_ARROW, false), ItemData.AIR));
        assertEquals(DisplayItemPose.ATTACHABLE_3D, DisplayItemPose.classify(null, null, mapping(Items.SPYGLASS, false), ItemData.AIR));
        assertEquals(DisplayItemPose.HAND_EQUIPPED, DisplayItemPose.classify(null, null, mapping(Items.DIAMOND_SWORD, false), ItemData.AIR));
        assertEquals(DisplayItemPose.HAND_EQUIPPED, DisplayItemPose.classify(null, null, mapping(Items.DEBUG_STICK, false), ItemData.AIR));

        // 2D flat-sprite Bedrock block-items classify as FLAT_ITEM even with a BlockDefinition,
        // while 3D cubes / panes / full-block lanterns stay BLOCK.
        for (Item flatBlock : new Item[]{
                Items.TORCH, Items.POPPY, Items.OAK_SAPLING, Items.IRON_BARS, Items.LANTERN,
                Items.RAIL, Items.AMETHYST_CLUSTER, Items.COBWEB, Items.BARRIER, Items.LIGHT
        }) {
            assertEquals(DisplayItemPose.FLAT_ITEM, DisplayItemPose.classify(null, null, mapping(flatBlock, true), blockItemData),
                    flatBlock.javaKey().value());
        }
        for (Item cubeBlock : new Item[]{
                Items.STONE, Items.GLASS_PANE, Items.SEA_LANTERN, Items.JACK_O_LANTERN, Items.MANGROVE_ROOTS
        }) {
            assertEquals(DisplayItemPose.BLOCK, DisplayItemPose.classify(null, null, mapping(cubeBlock, true), blockItemData),
                    cubeBlock.javaKey().value());
        }

        assertEquals(DisplayItemPose.SpecialItem.SKULL, DisplayItemPose.classifySpecialItem(mapping(Items.PLAYER_HEAD, true)));
        assertEquals(DisplayItemPose.SpecialItem.DRAGON_HEAD, DisplayItemPose.classifySpecialItem(mapping(Items.DRAGON_HEAD, true)));
        assertEquals(DisplayItemPose.SpecialItem.SHIELD, DisplayItemPose.classifySpecialItem(mapping(Items.SHIELD, false)));
        assertEquals(DisplayItemPose.SpecialItem.TRIDENT, DisplayItemPose.classifySpecialItem(mapping(Items.TRIDENT, false)));
        assertEquals(DisplayItemPose.SpecialItem.CROSSBOW, DisplayItemPose.classifySpecialItem(mapping(Items.CROSSBOW, false)));
        assertEquals(DisplayItemPose.SpecialItem.SPEAR, DisplayItemPose.classifySpecialItem(mapping(Items.DIAMOND_SPEAR, false)));
        assertEquals(DisplayItemPose.SpecialItem.DECORATED_POT, DisplayItemPose.classifySpecialItem(mapping(Items.DECORATED_POT, true)));
        assertEquals(DisplayItemPose.SpecialItem.POINTED_DRIPSTONE, DisplayItemPose.classifySpecialItem(mapping(Items.POINTED_DRIPSTONE, true)));
        assertEquals(DisplayItemPose.SpecialItem.BOW, DisplayItemPose.classifySpecialItem(mapping(Items.BOW, false)));
        assertEquals(DisplayItemPose.SpecialItem.SPYGLASS, DisplayItemPose.classifySpecialItem(mapping(Items.SPYGLASS, false)));
        assertEquals(DisplayItemPose.SpecialItem.NONE, DisplayItemPose.classifySpecialItem(mapping(Items.DIAMOND_SWORD, false)));
    }

    @Test
    void contextTransformsHandleShieldSpearLeftHandMirroringAndSkulls() {
        // Shield uses Java item/shield.json across all contexts (e.g. fixed scale 0.55, head identity + outer Y=180).
        DisplayTransform.PostTransform shieldFixed = DisplayTransform.forItem(
                DisplayContext.FIXED, DisplayItemPose.SHIELD, DisplayItemPose.SpecialItem.SHIELD);
        assertEquals(0.55f, shieldFixed.scale(), 1e-5f);
        assertVec(Vector3f.from(4.5f / 16.0f, 4.5f / 16.0f, 5.0f / 16.0f), shieldFixed.translation(), 1e-5f);

        DisplayTransform.PostTransform spearThirdPerson = DisplayTransform.forItem(
                DisplayContext.THIRD_PERSON_RIGHT_HAND, DisplayItemPose.SPEAR, DisplayItemPose.SpecialItem.SPEAR);
        assertEquals(1.7f, spearThirdPerson.scale(), 1e-5f);

        DisplayTransform.PostTransform rightFirstPerson = DisplayTransform.forItem(
                DisplayContext.FIRST_PERSON_RIGHT_HAND, DisplayItemPose.HAND_EQUIPPED, DisplayItemPose.SpecialItem.NONE);
        DisplayTransform.PostTransform leftFirstPerson = DisplayTransform.forItem(
                DisplayContext.FIRST_PERSON_LEFT_HAND, DisplayItemPose.HAND_EQUIPPED, DisplayItemPose.SpecialItem.NONE);
        assertEquals(-rightFirstPerson.translation().getX(), leftFirstPerson.translation().getX(), 1e-5f);

        DisplayTransform.PostTransform skullFixed = DisplayTransform.forItem(
                DisplayContext.FIXED, DisplayItemPose.PLAYER_HEAD, DisplayItemPose.SpecialItem.SKULL);
        assertVec(Vector3f.from(0.0f, 0.25f, 0.0f), skullFixed.translation(), 1e-5f);

        DisplayTransform.PostTransform dragonGui = DisplayTransform.forItem(
                DisplayContext.GUI, DisplayItemPose.PLAYER_HEAD, DisplayItemPose.SpecialItem.DRAGON_HEAD);
        assertEquals(0.6f, dragonGui.scale(), 1e-5f);

        assertVec(Vector3f.from(0.5f, 0.5f, 0.5f), DisplayTransform.PostTransform.BLOCK_DISPLAY.translation(), 1e-5f);
        assertVec(Vector3f.from(0.5f, 0.5f, 0.5f), DisplayTransform.PostTransform.BLOCK_DISPLAY.postRotationTranslation(), 1e-5f);
    }

    @Test
    void foldedContextTransformMatchesOriginalBoneChainForEveryContextAndMidSlerp() {
        Vector3f probe = Vector3f.from(0.37f, -0.61f, 0.43f);
        Vector3f baseTranslation = Vector3f.from(0.4f, -0.25f, 1.1f);
        Quaternionf leftRot = Quaternionf.fromAngleDegAxis(35.0f, 0.2f, 0.9f, -0.3f).normalize();
        Vector3f nonUniformScale = Vector3f.from(2.0f, 0.5f, 1.35f);
        Quaternionf rightRotStart = Quaternionf.fromAngleDegAxis(25.0f, 1.0f, 0.0f, 0.0f);
        Quaternionf rightRotEnd = Quaternionf.fromAngleDegAxis(130.0f, 0.0f, 0.6f, 0.8f).normalize();

        for (DisplayContext ctx : DisplayContext.VALUES) {
            for (DisplayItemPose pose : DisplayItemPose.VALUES) {
                for (DisplayItemPose.SpecialItem special : DisplayItemPose.SpecialItem.values()) {
                    DisplayTransform.PostTransform post = DisplayTransform.forItem(ctx, pose, special);
                    assertFoldedMatches(probe, baseTranslation, leftRot, nonUniformScale, rightRotStart, post);

                    // Verify SLERP bi-invariance at an intermediate interpolation frame (u = 0.37).
                    float u = 0.37f;
                    Quaternionf rightMidOriginal = slerp(rightRotStart, rightRotEnd, u);
                    Quaternionf rightMidFolded = slerp(
                            DisplayRotationUtils.normalizeQuaternion(rightRotStart.mul(post.rotation())),
                            DisplayRotationUtils.normalizeQuaternion(rightRotEnd.mul(post.rotation())),
                            u
                    );
                    Vector3f expected = applyOriginal(probe, baseTranslation, leftRot, nonUniformScale, rightMidOriginal, post);
                    Vector3f actual = applyFolded(probe, baseTranslation, leftRot, nonUniformScale.mul(post.scale()), rightMidFolded, post.postRotationTranslation());
                    assertVec(expected, actual, 1e-4f);
                }
            }
        }
        assertFoldedMatches(probe, baseTranslation, leftRot, nonUniformScale, rightRotStart, DisplayTransform.PostTransform.BLOCK_DISPLAY);
    }

    private static void assertFoldedMatches(
            Vector3f probe,
            Vector3f baseTranslation,
            Quaternionf leftRot,
            Vector3f baseScale,
            Quaternionf rightRot,
            DisplayTransform.PostTransform post
    ) {
        Vector3f original = applyOriginal(probe, baseTranslation, leftRot, baseScale, rightRot, post);
        Quaternionf foldedRight = DisplayRotationUtils.normalizeQuaternion(rightRot.mul(post.rotation()));
        Vector3f folded = applyFolded(probe, baseTranslation, leftRot, baseScale.mul(post.scale()), foldedRight, post.postRotationTranslation());
        assertVec(original, folded, 1e-4f);
    }

    private static Vector3f applyOriginal(
            Vector3f v, Vector3f t, Quaternionf rl, Vector3f s, Quaternionf rr, DisplayTransform.PostTransform post
    ) {
        Vector3f afterPost = post.rotation().rotate(v.mul(post.scale())).add(post.translation());
        return rl.rotate(rr.rotate(afterPost).mul(s)).add(t);
    }

    private static Vector3f applyFolded(
            Vector3f v, Vector3f t, Quaternionf rl, Vector3f sFolded, Quaternionf rrFolded, Vector3f postTrans
    ) {
        return rl.rotate(rrFolded.rotate(v.add(postTrans)).mul(sFolded)).add(t);
    }

    private static Quaternionf slerp(Quaternionf a, Quaternionf b, float u) {
        double dot = a.getX() * b.getX() + a.getY() * b.getY() + a.getZ() * b.getZ() + a.getW() * b.getW();
        double sign = dot < 0.0 ? -1.0 : 1.0;
        double theta = Math.acos(Math.min(1.0, Math.abs(dot)));
        double sinTheta = Math.sin(theta);
        double wa = sinTheta > 1e-4 ? Math.sin((1.0 - u) * theta) / sinTheta : (1.0 - u);
        double wb = sign * (sinTheta > 1e-4 ? Math.sin(u * theta) / sinTheta : u);
        return DisplayRotationUtils.normalizeQuaternion(Quaternionf.from(
                (float) (wa * a.getX() + wb * b.getX()),
                (float) (wa * a.getY() + wb * b.getY()),
                (float) (wa * a.getZ() + wb * b.getZ()),
                (float) (wa * a.getW() + wb * b.getW())
        ));
    }

    @Test
    void shadowPackingClampsAndPreservesPrecision() {
        assertEquals(0, DisplayShadow.packVariant(0.0f, 0.5f));
        assertEquals(0, DisplayShadow.packVariant(Float.NaN, 0.5f));

        int packed = DisplayShadow.packVariant(100.0f, 2.0f);
        assertEquals(32.0f, (packed >> 8) / 256.0f, 0.01f);
        assertEquals(1.0f, (packed & 0xFF) / 255.0f, 0.01f);

        assertEquals(-0.534375f, DisplayShadow.packOffsetMarkVariant(-0.534375f) / 512.0f - 32.0f, 0.005f);
        assertEquals(32 * 512, DisplayShadow.packOffsetMarkVariant(Float.NaN));
    }

    private static ItemMapping mapping(Item item, boolean block) {
        ItemMapping mapping = mock(ItemMapping.class);
        when(mapping.getJavaItem()).thenReturn(item);
        when(mapping.isBlock()).thenReturn(block);
        return mapping;
    }

    private static void assertVec(Vector3f expected, Vector3f actual, float eps) {
        assertEquals(expected.getX(), actual.getX(), eps);
        assertEquals(expected.getY(), actual.getY(), eps);
        assertEquals(expected.getZ(), actual.getZ(), eps);
    }
}
