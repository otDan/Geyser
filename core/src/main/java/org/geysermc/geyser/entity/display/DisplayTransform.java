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
 * Computes Java {@code ItemDisplayContext} and block-origin post-transforms, alongside the
 * Bedrock {@code rightitem} grip neutralizer tables baked into {@code GeyserIntegratedPack}.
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

    /**
     * The transform Bedrock automatically applies to an item attached to a {@code rightitem} bone.
     * Translation is in Bedrock model pixels and rotation is in Bedrock entity Euler degrees.
     */
    public record HeldTransform(Vector3f translationPixels, Vector3f rotationDegrees, float scale) {
        public static final HeldTransform IDENTITY = new HeldTransform(Vector3f.ZERO, Vector3f.ZERO, 1.0f);
    }

    /**
     * The bone-space values needed to cancel {@link #heldTransform(DisplayItemPose)}.
     * These values match the {@code neut_scale}, {@code neut_rot}, and {@code neut_trans}
     * expressions in {@code GeyserIntegratedPack}'s {@code animations/display.animation.json}.
     */
    public record NeutralTransform(Vector3f translationPixels, Vector3f rotationDegrees, float scale) {
        public static final NeutralTransform IDENTITY = new NeutralTransform(Vector3f.ZERO, Vector3f.ZERO, 1.0f);
    }

    // Bedrock's rightitem applies:
    // - flat/generated items: P * item/generated thirdperson_righthand (t=[0, 3, 1], r=[0, 0, 0], s=0.55)
    // - handheld items (hand_equipped): legacy pre-1.9 RenderBiped (y=0.1875, s=0.625, Rx=-100, Ry=45) +
    //   ItemRenderer (y=-0.3, s=1.5, Ry=50, Rz=335, quadOffset=[-0.9375, -0.0625, -0.03125])
    // - blocks: legacy pre-1.9 RenderBiped (t=[0, 0.1875, -0.3125], Rx=20, Ry=45, s=0.375)
    // - 3D attachables: their own model/binding is already in hand space
    private static final HeldTransform FLAT_HELD = new HeldTransform(
            DisplayRotationUtils.bedrockRightItemHeldPositionPixels(Vector3f.from(0.0f, 3.0f, 1.0f)),
            DisplayRotationUtils.bedrockRightItemHeldEulerDegrees(0.0f, 0.0f, 0.0f),
            0.55f
    );
    private static final HeldTransform HANDHELD_HELD = new HeldTransform(
            DisplayRotationUtils.bedrockLegacyHandheldPositionPixels(
                    0.1875f, 0.625f, -100.0f, 45.0f,
                    -0.3f, 1.5f, 50.0f, 335.0f,
                    -0.9375f, -0.0625f, -0.03125f
            ),
            DisplayRotationUtils.bedrockLegacyHandheldEulerDegrees(-100.0f, 45.0f, 50.0f, 335.0f),
            0.625f * 1.5f
    );
    private static final HeldTransform BLOCK_HELD = new HeldTransform(
            DisplayRotationUtils.bedrockLegacyBlockPositionPixels(0.1875f, -0.3125f),
            DisplayRotationUtils.bedrockLegacyBlockEulerDegrees(20.0f, 45.0f),
            0.375f
    );

    private static final NeutralTransform FLAT_NEUTRAL = neutralize(FLAT_HELD);
    private static final NeutralTransform HANDHELD_NEUTRAL = neutralize(HANDHELD_HELD);
    private static final NeutralTransform BLOCK_NEUTRAL = neutralize(BLOCK_HELD);

    /**
     * Bedrock's vanilla shield attachable runs {@code animation.shield.wield_third_person}
     * ({@code rotation} [-90, 0, 90], {@code scale} [1, -1, -1]), while Java's shield renderer
     * ignores the HEAD display transform and draws the shield upright at the display origin.
     */
    private static final PostTransform SHIELD_HEAD_TRANSFORM = createShieldHeadTransform();

    private static final Vector3f TRIDENT_WIELD_CENTER_BLOCKS = Vector3f.from(0.0f, 0.0f, 0.5f / 16.0f);
    private static final Quaternionf TRIDENT_UPRIGHT_ROT = Quaternionf.fromAngleDegAxis(-90.0f, 1.0f, 0.0f, 0.0f);
    private static final Quaternionf TRIDENT_2D_SPRITE_ROT =
            Quaternionf.fromAngleDegAxis(-45.0f, 0.0f, 0.0f, 1.0f).mul(TRIDENT_UPRIGHT_ROT);
    private static final float TRIDENT_2D_SPRITE_SCALE = 0.68f;

    private static final Quaternionf CROSSBOW_WIELD_ROT =
            DisplayRotationUtils.fromBedrockEulerDegrees(Vector3f.from(0.0f, -3.0f, 3.25f));
    private static final Vector3f CROSSBOW_WIELD_CENTER_BLOCKS = CROSSBOW_WIELD_ROT
            .rotate(DisplayRotationUtils.worldToBedrockPosition(Vector3f.from(0.0f, -5.0f, -3.0f)))
            .add(DisplayRotationUtils.worldToBedrockPosition(Vector3f.from(0.5f, -0.5f, -1.5f)))
            .div(16.0f);
    private static final Quaternionf CROSSBOW_NEUTRAL_ROT =
            Quaternionf.fromAngleDegAxis(-139.0f, 0.0f, 0.0f, 1.0f).mul(CROSSBOW_WIELD_ROT.conjugate());

    private DisplayTransform() {
    }

    public static HeldTransform heldTransform(DisplayItemPose pose) {
        return switch (pose) {
            case BLOCK -> BLOCK_HELD;
            case HAND_EQUIPPED -> HANDHELD_HELD;
            case ATTACHABLE_3D -> HeldTransform.IDENTITY;
            case FLAT_ITEM -> FLAT_HELD;
        };
    }

    public static NeutralTransform neutralTransform(DisplayItemPose pose) {
        return switch (pose) {
            case BLOCK -> BLOCK_NEUTRAL;
            case HAND_EQUIPPED -> HANDHELD_NEUTRAL;
            case ATTACHABLE_3D -> NeutralTransform.IDENTITY;
            case FLAT_ITEM -> FLAT_NEUTRAL;
        };
    }

    public static NeutralTransform neutralize(HeldTransform held) {
        return new NeutralTransform(
                held.translationPixels().mul(-1.0f),
                DisplayRotationUtils.inverseBedrockEulerDegrees(held.rotationDegrees()),
                1.0f / held.scale()
        );
    }

    /**
     * Resolves the Java {@code ItemDisplayRenderer} inner transform (including its outer
     * {@code Y=180} rotation composed with standard {@code ItemDisplayContext} transforms).
     */
    public static PostTransform forItem(
            DisplayContext context,
            DisplayItemPose pose,
            DisplayItemPose.SpecialItem specialItem
    ) {
        return switch (specialItem) {
            case SHIELD -> context == DisplayContext.HEAD
                    ? SHIELD_HEAD_TRANSFORM
                    : flatItemContextTransform(context);
            case SKULL -> skullItemContextTransform(context);
            case TRIDENT -> tridentItemContextTransform(context);
            case CROSSBOW -> crossbowItemContextTransform(context);
            case NONE -> switch (pose) {
                case BLOCK -> blockItemContextTransform(context);
                case HAND_EQUIPPED -> handheldItemContextTransform(context);
                case FLAT_ITEM, ATTACHABLE_3D -> flatItemContextTransform(context);
            };
        };
    }

    private static PostTransform createShieldHeadTransform() {
        Quaternionf wieldRotation = DisplayRotationUtils.fromBedrockEulerDegrees(Vector3f.from(-90.0f, 0.0f, 90.0f));
        // Outer Java Y=180 composed with scale [1, -1, -1] (orientation Rx(180)) yields Rz(180).
        Quaternionf combined = Quaternionf.fromAngleDegAxis(180.0f, 0.0f, 0.0f, 1.0f).mul(wieldRotation.conjugate());
        return new PostTransform(Vector3f.from(-0.5f / 16.0f, -0.2f / 16.0f, 2.9f / 16.0f), combined, 1.0f);
    }

    private static PostTransform blockItemContextTransform(DisplayContext context) {
        // Combine ItemDisplayRenderer outer Y=180 with Mojang block/block.json display entries.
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
        // Combine ItemDisplayRenderer outer Y=180 with Mojang item/generated.json display entries.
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

    private static PostTransform skullItemContextTransform(DisplayContext context) {
        // Combine ItemDisplayRenderer outer Y=180 with Mojang item/template_skull.json display entries.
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

    private static PostTransform tridentItemContextTransform(DisplayContext context) {
        return switch (context) {
            case FIXED, GUI, GROUND, NONE, ON_SHELF ->
                    composeAttachableTransform(
                            flatItemContextTransform(context),
                            TRIDENT_2D_SPRITE_ROT,
                            TRIDENT_WIELD_CENTER_BLOCKS,
                            TRIDENT_2D_SPRITE_SCALE
                    );
            case THIRD_PERSON_RIGHT_HAND ->
                    composeAttachableTransform(
                            composedJavaTransform(Vector3f.from(11.0f / 16.0f, 1.0f / 16.0f, -2.0f / 16.0f), 0.0f, 60.0f, 0.0f, 1.0f, false),
                            TRIDENT_UPRIGHT_ROT,
                            TRIDENT_WIELD_CENTER_BLOCKS,
                            1.0f
                    );
            case THIRD_PERSON_LEFT_HAND ->
                    composeAttachableTransform(
                            composedJavaTransform(Vector3f.from(3.0f / 16.0f, 1.0f / 16.0f, 12.0f / 16.0f), 0.0f, 60.0f, 0.0f, 1.0f, true),
                            TRIDENT_UPRIGHT_ROT,
                            TRIDENT_WIELD_CENTER_BLOCKS,
                            1.0f
                    );
            case FIRST_PERSON_RIGHT_HAND ->
                    composeAttachableTransform(
                            composedJavaTransform(Vector3f.from(-3.0f / 16.0f, 1.0f / 16.0f, 1.0f / 16.0f), 0.0f, -90.0f, 25.0f, 1.0f, false),
                            TRIDENT_UPRIGHT_ROT,
                            TRIDENT_WIELD_CENTER_BLOCKS,
                            1.0f
                    );
            case FIRST_PERSON_LEFT_HAND ->
                    composeAttachableTransform(
                            composedJavaTransform(Vector3f.from(13.0f / 16.0f, 1.0f / 16.0f, 1.0f / 16.0f), 0.0f, 90.0f, -25.0f, 1.0f, true),
                            TRIDENT_UPRIGHT_ROT,
                            TRIDENT_WIELD_CENTER_BLOCKS,
                            1.0f
                    );
            case HEAD ->
                    composeAttachableTransform(
                            flatItemContextTransform(DisplayContext.HEAD),
                            TRIDENT_UPRIGHT_ROT,
                            TRIDENT_WIELD_CENTER_BLOCKS,
                            1.0f
                    );
        };
    }

    private static PostTransform crossbowItemContextTransform(DisplayContext context) {
        PostTransform base = switch (context) {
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
        return composeAttachableTransform(base, CROSSBOW_NEUTRAL_ROT, CROSSBOW_WIELD_CENTER_BLOCKS, 1.0f);
    }

    private static PostTransform composeAttachableTransform(
            PostTransform context,
            Quaternionf attachableNeutralRot,
            Vector3f attachableCenterBlocks,
            float extraScale
    ) {
        Quaternionf combinedRot = context.rotation().mul(attachableNeutralRot);
        float combinedScale = context.scale() * extraScale;
        Vector3f scaledCenter = attachableCenterBlocks.mul(combinedScale);
        Vector3f combinedTrans = context.translation().sub(combinedRot.rotate(scaledCenter));
        return new PostTransform(combinedTrans, combinedRot, combinedScale);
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
