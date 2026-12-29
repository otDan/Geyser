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

/**
 * Computes Java {@code ItemDisplayContext} and block-origin post-transforms.
 * <p>
 * Bedrock's implicit {@code rightitem} hand grip transforms are neutralized on the client via
 * {@code animation.geyser.display.hand} (keyed by {@link DisplayItemPose#id()}), so every
 * context method below maps directly from Mojang's Java item model {@code display} definitions.
 */
public final class DisplayTransform {

    /**
     * Context/block inner transform {@code T(translation) * R(rotation) * (scale * I)}.
     * <p>
     * Because {@code scale} is uniform and quaternion SLERP is bi-invariant under right-multiplication
     * by a constant rotation, {@code rotation} and {@code scale} fold cleanly into the base
     * {@code right_rot} and {@code scale} bones, leaving only {@code postRotationTranslation}
     * ({@code R^-1 * translation / scale}) for the {@code post_trans} bone.
     */
    public record PostTransform(
            Vector3f translation,
            Quaternionf rotation,
            float scale,
            Vector3f postRotationTranslation
    ) {
        public PostTransform(Vector3f translation, Quaternionf rotation, float scale) {
            this(
                    translation,
                    DisplayRotationUtils.normalizeQuaternion(rotation),
                    scale,
                    computePostRotationTranslation(translation, DisplayRotationUtils.normalizeQuaternion(rotation), scale)
            );
        }

        public static final PostTransform IDENTITY = new PostTransform(Vector3f.ZERO, Quaternionf.IDENTITY, 1.0f);

        /**
         * Java {@code BlockDisplay} geometry spans {@code [0, 0, 0]..[1, 1, 1]} in post-transform
         * space, whereas Bedrock's normalized block cube is centered on {@code (0, 0, 0)}.
         */
        public static final PostTransform BLOCK_DISPLAY = new PostTransform(
                Vector3f.from(0.5f, 0.5f, 0.5f),
                Quaternionf.IDENTITY,
                1.0f
        );

        public Vector3f bedrockEulerRotation() {
            return DisplayRotationUtils.toBedrockEulerDegrees(rotation);
        }

        private static Vector3f computePostRotationTranslation(Vector3f translation, Quaternionf unitRotation, float scale) {
            if (scale == 0.0f || translation.equals(Vector3f.ZERO)) {
                return Vector3f.ZERO;
            }
            return unitRotation.conjugate().rotate(translation).div(scale);
        }
    }

    private DisplayTransform() {
    }

    /**
     * Resolves the Java {@code ItemDisplayRenderer} inner transform (including its outer
     * {@code Y=180} rotation composed with the item's {@code ItemDisplayContext} transform).
     */
    public static PostTransform forItem(
            DisplayContext context,
            DisplayItemPose pose,
            DisplayItemPose.SpecialItem specialItem
    ) {
        return switch (specialItem) {
            case SHIELD -> shieldItemContextTransform(context);
            case SKULL -> skullItemContextTransform(context);
            case DRAGON_HEAD -> dragonHeadContextTransform(context);
            case TRIDENT -> tridentItemContextTransform(context);
            case CROSSBOW -> crossbowItemContextTransform(context);
            case SPEAR -> spearItemContextTransform(context);
            case BANNER -> bannerItemContextTransform(context);
            case DECORATED_POT -> decoratedPotContextTransform(context);
            case POINTED_DRIPSTONE -> pointedDripstoneContextTransform(context);
            case BOW -> bowItemContextTransform(context);
            case SPYGLASS -> spyglassItemContextTransform(context);
            case NONE -> switch (pose) {
                case BLOCK -> blockItemContextTransform(context);
                case HAND_EQUIPPED -> handheldItemContextTransform(context);
                default -> flatItemContextTransform(context);
            };
        };
    }

    private static PostTransform blockItemContextTransform(DisplayContext context) {
        // Mojang block/block.json display entries.
        return switch (context) {
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 2.5f / 16.0f, 0.0f), 75.0f, 45.0f, 0.0f, 0.375f, true);
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 2.5f / 16.0f, 0.0f), 75.0f, 45.0f, 0.0f, 0.375f, false);
            case FIRST_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 225.0f, 0.0f, 0.4f, true);
            case FIRST_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 45.0f, 0.0f, 0.4f, false);
            case GUI ->
                    composedJavaTransform(Vector3f.ZERO, 30.0f, 225.0f, 0.0f, 0.625f, false);
            case GROUND ->
                    composedJavaTransform(Vector3f.from(0.0f, 3.0f / 16.0f, 0.0f), 0.0f, 0.0f, 0.0f, 0.25f, false);
            case FIXED ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 0.0f, 0.0f, 0.5f, false);
            case ON_SHELF ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 180.0f, 0.0f, 1.0f, false);
            case NONE, HEAD ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 0.0f, 0.0f, 1.0f, false);
        };
    }

    private static PostTransform flatItemContextTransform(DisplayContext context) {
        // Mojang item/generated.json display entries.
        return switch (context) {
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 3.0f / 16.0f, 1.0f / 16.0f), 0.0f, 0.0f, 0.0f, 0.55f, true);
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 3.0f / 16.0f, 1.0f / 16.0f), 0.0f, 0.0f, 0.0f, 0.55f, false);
            case FIRST_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(1.13f / 16.0f, 3.2f / 16.0f, 1.13f / 16.0f), 0.0f, -90.0f, 25.0f, 0.68f, true);
            case FIRST_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(1.13f / 16.0f, 3.2f / 16.0f, 1.13f / 16.0f), 0.0f, -90.0f, 25.0f, 0.68f, false);
            case HEAD ->
                    composedJavaTransform(Vector3f.from(0.0f, 13.0f / 16.0f, 7.0f / 16.0f), 0.0f, 180.0f, 0.0f, 1.0f, false);
            case GROUND ->
                    composedJavaTransform(Vector3f.from(0.0f, 2.0f / 16.0f, 0.0f), 0.0f, 0.0f, 0.0f, 0.5f, false);
            case FIXED, ON_SHELF ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 180.0f, 0.0f, 1.0f, false);
            case NONE, GUI ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 0.0f, 0.0f, 1.0f, false);
        };
    }

    private static PostTransform handheldItemContextTransform(DisplayContext context) {
        // Mojang item/handheld.json display entries.
        return switch (context) {
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 4.0f / 16.0f, 0.5f / 16.0f), 0.0f, 90.0f, -55.0f, 0.85f, true);
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 4.0f / 16.0f, 0.5f / 16.0f), 0.0f, -90.0f, 55.0f, 0.85f, false);
            case FIRST_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(1.13f / 16.0f, 3.2f / 16.0f, 1.13f / 16.0f), 0.0f, 90.0f, -25.0f, 0.68f, true);
            case FIRST_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(1.13f / 16.0f, 3.2f / 16.0f, 1.13f / 16.0f), 0.0f, -90.0f, 25.0f, 0.68f, false);
            default -> flatItemContextTransform(context);
        };
    }

    private static PostTransform shieldItemContextTransform(DisplayContext context) {
        // Mojang item/shield.json display entries.
        return switch (context) {
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(10.0f / 16.0f, 6.0f / 16.0f, -4.0f / 16.0f), 0.0f, 90.0f, 0.0f, 1.0f, false);
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(10.0f / 16.0f, 6.0f / 16.0f, 12.0f / 16.0f), 0.0f, 90.0f, 0.0f, 1.0f, true);
            case FIRST_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(-10.0f / 16.0f, 1.75f / 16.0f, -10.0f / 16.0f), 0.0f, 180.0f, 5.0f, 1.25f, false);
            case FIRST_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(10.0f / 16.0f, 0.0f, -10.0f / 16.0f), 0.0f, 180.0f, 5.0f, 1.25f, true);
            case GUI ->
                    composedJavaTransform(Vector3f.from(2.0f / 16.0f, 3.0f / 16.0f, 0.0f), 15.0f, -25.0f, -5.0f, 0.65f, false);
            case FIXED ->
                    composedJavaTransform(Vector3f.from(-4.5f / 16.0f, 4.5f / 16.0f, -5.0f / 16.0f), 0.0f, 180.0f, 0.0f, 0.55f, false);
            case ON_SHELF ->
                    composedJavaTransform(Vector3f.from(11.0f / 16.0f, 18.5f / 16.0f, 8.7f / 16.0f), 0.0f, 0.0f, 0.0f, 1.4f, false);
            case GROUND ->
                    composedJavaTransform(Vector3f.from(2.0f / 16.0f, 4.0f / 16.0f, 2.0f / 16.0f), 0.0f, 0.0f, 0.0f, 0.25f, false);
            case NONE, HEAD ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 0.0f, 0.0f, 1.0f, false);
        };
    }

    private static PostTransform skullItemContextTransform(DisplayContext context) {
        // Mojang item/template_skull.json display entries.
        return switch (context) {
            case GUI ->
                    composedJavaTransform(Vector3f.from(0.0f, 3.0f / 16.0f, 0.0f), 30.0f, 45.0f, 0.0f, 1.0f, false);
            case FIXED ->
                    composedJavaTransform(Vector3f.from(0.0f, 4.0f / 16.0f, 0.0f), 0.0f, 180.0f, 0.0f, 1.0f, false);
            case ON_SHELF ->
                    composedJavaTransform(Vector3f.from(0.0f, 8.0f / 16.0f, 0.0f), 0.0f, 0.0f, 0.0f, 2.0f, false);
            case GROUND ->
                    composedJavaTransform(Vector3f.from(0.0f, 3.0f / 16.0f, 0.0f), 0.0f, 0.0f, 0.0f, 0.5f, false);
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 3.0f / 16.0f, 0.0f), 45.0f, 45.0f, 0.0f, 0.5f, false);
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 3.0f / 16.0f, 0.0f), 45.0f, 45.0f, 0.0f, 0.5f, true);
            case NONE, HEAD, FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 0.0f, 0.0f, 1.0f, false);
        };
    }

    private static PostTransform dragonHeadContextTransform(DisplayContext context) {
        // Mojang item/dragon_head.json display overrides (inherits item/template_skull).
        return switch (context) {
            case GUI ->
                    composedJavaTransform(Vector3f.from(-2.0f / 16.0f, 2.0f / 16.0f, 0.0f), 30.0f, 45.0f, 0.0f, 0.6f, false);
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, -1.0f / 16.0f, 2.0f / 16.0f), 0.0f, 180.0f, 0.0f, 0.5f, false);
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, -1.0f / 16.0f, 2.0f / 16.0f), 0.0f, 180.0f, 0.0f, 0.5f, true);
            default -> skullItemContextTransform(context);
        };
    }

    private static PostTransform tridentItemContextTransform(DisplayContext context) {
        // Mojang item/trident_in_hand.json display entries (Bedrock renders the 3D trident mesh in rightitem).
        return switch (context) {
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(11.0f / 16.0f, 17.0f / 16.0f, -2.0f / 16.0f), 0.0f, 60.0f, 0.0f, 1.0f, false);
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(3.0f / 16.0f, 17.0f / 16.0f, 12.0f / 16.0f), 0.0f, 60.0f, 0.0f, 1.0f, true);
            case FIRST_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(-3.0f / 16.0f, 17.0f / 16.0f, 1.0f / 16.0f), 0.0f, -90.0f, 25.0f, 1.0f, false);
            case FIRST_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(13.0f / 16.0f, 17.0f / 16.0f, 1.0f / 16.0f), 0.0f, 90.0f, -25.0f, 1.0f, true);
            case GUI ->
                    composedJavaTransform(Vector3f.from(2.0f / 16.0f, 3.0f / 16.0f, 0.0f), 15.0f, -25.0f, -5.0f, 0.65f, false);
            case FIXED ->
                    composedJavaTransform(Vector3f.from(-2.0f / 16.0f, 4.0f / 16.0f, -5.0f / 16.0f), 0.0f, 180.0f, 0.0f, 0.5f, false);
            case GROUND ->
                    composedJavaTransform(Vector3f.from(4.0f / 16.0f, 4.0f / 16.0f, 2.0f / 16.0f), 0.0f, 0.0f, 0.0f, 0.25f, false);
            case HEAD, NONE, ON_SHELF ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 0.0f, 0.0f, 1.0f, false);
        };
    }

    private static PostTransform crossbowItemContextTransform(DisplayContext context) {
        // Mojang item/crossbow.json display entries (inherits item/generated).
        return switch (context) {
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(2.0f / 16.0f, 0.1f / 16.0f, -3.0f / 16.0f), -90.0f, 0.0f, -60.0f, 0.9f, false);
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(2.0f / 16.0f, 0.1f / 16.0f, -3.0f / 16.0f), -90.0f, 0.0f, 30.0f, 0.9f, true);
            case FIRST_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(1.13f / 16.0f, 3.2f / 16.0f, 1.13f / 16.0f), -90.0f, 0.0f, -55.0f, 0.68f, false);
            case FIRST_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(1.13f / 16.0f, 3.2f / 16.0f, 1.13f / 16.0f), -90.0f, 0.0f, 35.0f, 0.68f, true);
            default -> flatItemContextTransform(context);
        };
    }

    private static PostTransform spearItemContextTransform(DisplayContext context) {
        // Mojang item/spear_in_hand.json display entries (inherits item/generated).
        return switch (context) {
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 2.0f / 16.0f, 2.0f / 16.0f), 5.0f, 270.0f, -40.0f, 1.7f, false);
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 2.0f / 16.0f, 2.0f / 16.0f), 5.0f, -270.0f, 40.0f, 1.7f, true);
            case FIRST_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(3.13f / 16.0f, 2.0f / 16.0f, 0.13f / 16.0f), -20.0f, 90.0f, -35.0f, 1.36f, false);
            case FIRST_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(3.13f / 16.0f, 2.0f / 16.0f, 0.13f / 16.0f), -20.0f, -90.0f, 35.0f, 1.36f, true);
            default -> flatItemContextTransform(context);
        };
    }

    private static PostTransform bannerItemContextTransform(DisplayContext context) {
        // Mojang item/template_banner.json display entries.
        return switch (context) {
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 2.0f / 16.0f, 0.5f / 16.0f), 0.0f, 90.0f, 0.0f, 0.375f, false);
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 2.0f / 16.0f, 0.5f / 16.0f), 0.0f, 90.0f, 0.0f, 0.375f, true);
            case FIRST_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 90.0f, 0.0f, 0.375f, false);
            case FIRST_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 90.0f, 0.0f, 0.375f, true);
            case GUI ->
                    composedJavaTransform(Vector3f.from(0.0f, -3.25f / 16.0f, 0.0f), 30.0f, 20.0f, 0.0f, 0.5325f, false);
            case GROUND ->
                    composedJavaTransform(Vector3f.from(0.0f, 1.0f / 16.0f, 0.0f), 0.0f, 0.0f, 0.0f, 0.25f, false);
            case HEAD ->
                    composedJavaTransform(Vector3f.from(0.0f, 16.0f / 16.0f, 7.0f / 16.0f), 0.0f, 180.0f, 0.0f, 1.5f, false);
            case FIXED ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 180.0f, 0.0f, 0.5f, false);
            case NONE, ON_SHELF ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 0.0f, 0.0f, 1.0f, false);
        };
    }

    private static PostTransform decoratedPotContextTransform(DisplayContext context) {
        // Mojang item/decorated_pot.json display entries.
        return switch (context) {
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 2.0f / 16.0f, 0.5f / 16.0f), 0.0f, 90.0f, 0.0f, 0.375f, false);
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, 2.0f / 16.0f, 0.5f / 16.0f), 0.0f, 90.0f, 0.0f, 0.375f, true);
            case FIRST_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 90.0f, 0.0f, 0.375f, false);
            case FIRST_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 90.0f, 0.0f, 0.375f, true);
            case GUI ->
                    composedJavaTransform(Vector3f.ZERO, 30.0f, 45.0f, 0.0f, 0.60f, false);
            case GROUND ->
                    composedJavaTransform(Vector3f.from(0.0f, 1.0f / 16.0f, 0.0f), 0.0f, 0.0f, 0.0f, 0.25f, false);
            case HEAD ->
                    composedJavaTransform(Vector3f.from(0.0f, 16.0f / 16.0f, 0.0f), 0.0f, 180.0f, 0.0f, 1.5f, false);
            case FIXED ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 180.0f, 0.0f, 0.5f, false);
            case NONE, ON_SHELF ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 0.0f, 0.0f, 1.0f, false);
        };
    }

    private static PostTransform pointedDripstoneContextTransform(DisplayContext context) {
        // Mojang item/pointed_dripstone.json display entries (inherits item/generated).
        return switch (context) {
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(-1.0f / 16.0f, -1.0f / 16.0f, 0.0f), 0.0f, 100.0f, 0.0f, 0.9f, false);
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(-1.0f / 16.0f, -1.0f / 16.0f, 0.0f), 0.0f, 100.0f, 0.0f, 0.9f, true);
            case FIRST_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, -2.0f / 16.0f, 0.0f), 0.0f, 100.0f, 0.0f, 0.9f, false);
            case FIRST_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, -2.0f / 16.0f, 0.0f), 0.0f, 100.0f, 0.0f, 0.9f, true);
            default -> flatItemContextTransform(context);
        };
    }

    private static PostTransform bowItemContextTransform(DisplayContext context) {
        // Mojang item/bow.json display entries (inherits item/generated).
        return switch (context) {
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(-1.0f / 16.0f, -2.0f / 16.0f, 2.5f / 16.0f), -80.0f, 260.0f, -40.0f, 0.9f, false);
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(-1.0f / 16.0f, -2.0f / 16.0f, 2.5f / 16.0f), -80.0f, -280.0f, 40.0f, 0.9f, true);
            case FIRST_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(1.13f / 16.0f, 3.2f / 16.0f, 1.13f / 16.0f), 0.0f, -90.0f, 25.0f, 0.68f, false);
            case FIRST_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(1.13f / 16.0f, 3.2f / 16.0f, 1.13f / 16.0f), 0.0f, 90.0f, -25.0f, 0.68f, true);
            default -> flatItemContextTransform(context);
        };
    }

    private static PostTransform spyglassItemContextTransform(DisplayContext context) {
        // Mojang item/spyglass_in_hand.json display entries.
        return switch (context) {
            case THIRD_PERSON_RIGHT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, -2.0f / 16.0f, 0.0f), 0.0f, 0.0f, 0.0f, 1.0f, false);
            case THIRD_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.from(0.0f, -2.0f / 16.0f, 0.0f), 0.0f, 0.0f, 0.0f, 1.0f, true);
            case GROUND ->
                    composedJavaTransform(Vector3f.ZERO, 90.0f, 0.0f, 0.0f, 1.0f, false);
            case GUI ->
                    composedJavaTransform(Vector3f.ZERO, -67.5f, 0.0f, 45.0f, 1.5f, false);
            case HEAD ->
                    composedJavaTransform(Vector3f.from(0.0f, 0.0f, -16.0f / 16.0f), 90.0f, 0.0f, 0.0f, 1.6f, false);
            case FIXED ->
                    composedJavaTransform(Vector3f.from(0.0f, 0.0f, -1.5f / 16.0f), 0.0f, 0.0f, 0.0f, 1.5f, false);
            case NONE, ON_SHELF, FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND ->
                    composedJavaTransform(Vector3f.ZERO, 0.0f, 0.0f, 0.0f, 1.0f, false);
        };
    }

    private static PostTransform composedJavaTransform(
            Vector3f translation, float rxDeg, float ryDeg, float rzDeg, float scale, boolean leftHand
    ) {
        // ItemDisplayRenderer applies POSITIVE_Y(180) before ItemTransform#apply(leftHand):
        // T(i*x, y, z) * R_XYZ(rx, i*ry, i*rz) * S where i = leftHand ? -1 : 1.
        int sign = leftHand ? -1 : 1;
        Vector3f adjustedTranslation = Vector3f.from(sign * translation.getX(), translation.getY(), translation.getZ());
        Vector3f worldTranslation = DisplayRotationUtils.composeJavaItemDisplayTranslation(adjustedTranslation);
        Quaternionf combined = DisplayRotationUtils.composeJavaItemDisplayRotation(rxDeg, sign * ryDeg, sign * rzDeg);
        return new PostTransform(worldTranslation, combined, scale);
    }
}
