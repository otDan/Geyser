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
import org.cloudburstmc.math.imaginary.Quaternionf;
import org.cloudburstmc.math.vector.Vector3f;

/**
 * Rotation and coordinate conversions between Java world space ({@code +X=East, +Y=Up, +Z=South})
 * and Bedrock entity animation bone space ({@code (x_m, y_m, z_m) = (+x_w, +y_w, -z_w)}).
 * <p>
 * Conjugating a Java world-space rotation by Bedrock's entity Z reflection preserves {@code Rx}
 * and negates {@code Ry, Rz}, giving {@code M([ex, ey, ez]) = Rz(-ez) * Ry(-ey) * Rx(+ex)}.
 */
public final class DisplayRotationUtils {
    private static final double[] OUTER_ITEM_DISPLAY_Y180 = axisDegDouble(180.0, 0.0, 1.0, 0.0);
    private static final double[] RIGHT_ITEM_HAND_PRE_ROT =
            mulDoubleQuat(axisDegDouble(90.0, 1.0, 0.0, 0.0), OUTER_ITEM_DISPLAY_Y180);

    private static final double GIMBAL_LOCK_THRESHOLD = 0.99999;
    private static final double ZERO_SNAP = 1e-12;

    private DisplayRotationUtils() {
    }

    /**
     * Normalizes an angle in degrees into {@code (-180, 180]} with positive zero,
     * returning {@code 0} for non-finite inputs.
     */
    public static float normalizeDegrees(float degrees) {
        if (!Float.isFinite(degrees)) {
            return 0.0f;
        }
        float wrapped = degrees % 360.0f;
        if (wrapped > 180.0f) {
            wrapped -= 360.0f;
        } else if (wrapped <= -180.0f) {
            wrapped += 360.0f;
        }
        return wrapped == 0.0f ? 0.0f : wrapped;
    }

    /**
     * Normalizes a quaternion to unit length in the canonical {@code w >= 0} hemisphere,
     * falling back to {@link Quaternionf#IDENTITY} on null, non-finite, or degenerate inputs.
     * Keeping {@code w >= 0} allows Bedrock Molang to reconstruct {@code w = sqrt(max(0, 1 - x^2 - y^2 - z^2))}
     * from only the {@code (x, y, z)} properties.
     */
    public static Quaternionf normalizeQuaternion(@Nullable Quaternionf quaternion) {
        if (quaternion == null) {
            return Quaternionf.IDENTITY;
        }
        double x = quaternion.getX();
        double y = quaternion.getY();
        double z = quaternion.getZ();
        double w = quaternion.getW();
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Double.isFinite(w)) {
            return Quaternionf.IDENTITY;
        }
        double normSq = x * x + y * y + z * z + w * w;
        if (normSq < ZERO_SNAP) {
            return Quaternionf.IDENTITY;
        }
        double invNorm = 1.0 / Math.sqrt(normSq);
        if (w < 0.0) {
            invNorm = -invNorm;
        }
        return Quaternionf.from(
                (float) snapNearZero(x * invNorm),
                (float) snapNearZero(y * invNorm),
                (float) snapNearZero(z * invNorm),
                (float) snapNearZero(w * invNorm)
        );
    }

    /**
     * Builds a Java intrinsic XYZ rotation quaternion {@code Rx(rx) * Ry(ry) * Rz(rz)},
     * matching Minecraft Java's {@code ItemTransform#apply}.
     */
    public static Quaternionf fromJavaEulerXYZDegrees(float rxDeg, float ryDeg, float rzDeg) {
        return toQuaternionf(fromJavaEulerXYZDouble(rxDeg, ryDeg, rzDeg));
    }

    /**
     * Composes Java {@code ItemDisplayRenderer}'s outer {@code Y=180} rotation with an item model's
     * {@code ItemTransform} rotation ({@code Ry(180) * Rx(rx) * Ry(ry) * Rz(rz)}).
     */
    public static Quaternionf composeJavaItemDisplayRotation(float rxDeg, float ryDeg, float rzDeg) {
        return toQuaternionf(mulDoubleQuat(OUTER_ITEM_DISPLAY_Y180, fromJavaEulerXYZDouble(rxDeg, ryDeg, rzDeg)));
    }

    /**
     * Applies Java {@code ItemDisplayRenderer}'s outer {@code Y=180} rotation to an item model's
     * {@code ItemTransform} translation vector: {@code (-x, y, -z)}.
     */
    public static Vector3f composeJavaItemDisplayTranslation(@Nullable Vector3f translation) {
        if (translation == null) {
            return Vector3f.ZERO;
        }
        return Vector3f.from(-translation.getX(), translation.getY(), -translation.getZ());
    }

    /**
     * Reconstructs the Java world-space quaternion represented by Bedrock entity bone Euler angles
     * ({@code Rz(-ez) * Ry(-ey) * Rx(+ex)}).
     */
    public static Quaternionf fromBedrockEulerDegrees(@Nullable Vector3f euler) {
        if (euler == null) {
            return Quaternionf.IDENTITY;
        }
        return toQuaternionf(fromBedrockEulerDouble(euler));
    }

    /**
     * Decomposes a Java world-space quaternion into Bedrock entity bone Euler angles {@code [ex, ey, ez]} in degrees.
     */
    public static Vector3f toBedrockEulerDegrees(@Nullable Quaternionf quaternion) {
        if (quaternion == null) {
            return Vector3f.ZERO;
        }
        return toBedrockEulerDegrees(quaternion.getX(), quaternion.getY(), quaternion.getZ(), quaternion.getW());
    }

    /**
     * Returns the inverse Bedrock entity bone Euler angles for the given rotation.
     */
    public static Vector3f inverseBedrockEulerDegrees(@Nullable Vector3f euler) {
        if (euler == null) {
            return Vector3f.ZERO;
        }
        double[] q = fromBedrockEulerDouble(euler);
        return toBedrockEulerDegrees(-q[0], -q[1], -q[2], q[3]);
    }

    /**
     * Converts a Java world-space translation into Bedrock entity bone coordinates {@code (+x, +y, -z)}.
     */
    public static Vector3f worldToBedrockPosition(@Nullable Vector3f worldTranslation) {
        if (worldTranslation == null) {
            return Vector3f.ZERO;
        }
        return Vector3f.from(worldTranslation.getX(), worldTranslation.getY(), -worldTranslation.getZ());
    }

    /**
     * Computes Bedrock's effective {@code rightitem} third-person grip rotation in entity bone Euler degrees
     * from a Java {@code THIRD_PERSON_RIGHT_HAND} display rotation {@code [rx, ry, rz]}.
     */
    public static Vector3f bedrockRightItemHeldEulerDegrees(float gripRxDeg, float gripRyDeg, float gripRzDeg) {
        double[] held = mulDoubleQuat(RIGHT_ITEM_HAND_PRE_ROT, fromJavaEulerXYZDouble(gripRxDeg, gripRyDeg, gripRzDeg));
        return toBedrockEulerDegrees(held[0], held[1], held[2], held[3]);
    }

    /**
     * Computes the Bedrock {@code rightitem} bone animation position (in pixels) representing
     * Bedrock's implicit third-person grip translation.
     */
    public static Vector3f bedrockRightItemHeldPositionPixels(@Nullable Vector3f gripTranslationPixels) {
        if (gripTranslationPixels == null) {
            return Vector3f.ZERO;
        }
        return worldToBedrockPosition(rotateDoubleQuat(RIGHT_ITEM_HAND_PRE_ROT, gripTranslationPixels));
    }

    /**
     * Computes Bedrock's effective {@code rightitem} third-person rotation in entity bone Euler degrees
     * for {@code minecraft:hand_equipped} items (pre-1.9 {@code RenderBiped} + {@code ItemRenderer} chain):
     * {@code Ry(180) * Rx(bipedRx) * Ry(bipedRy + itemRy) * Rz(itemRz) * Ry(180)}.
     */
    public static Vector3f bedrockLegacyHandheldEulerDegrees(
            float bipedRxDeg,
            float bipedRyDeg,
            float itemRyDeg,
            float itemRzDeg
    ) {
        double[] held = mulDoubleQuat(
                mulDoubleQuat(
                        mulDoubleQuat(OUTER_ITEM_DISPLAY_Y180, axisDegDouble(bipedRxDeg, 1.0, 0.0, 0.0)),
                        axisDegDouble((double) bipedRyDeg + (double) itemRyDeg, 0.0, 1.0, 0.0)
                ),
                mulDoubleQuat(axisDegDouble(itemRzDeg, 0.0, 0.0, 1.0), OUTER_ITEM_DISPLAY_Y180)
        );
        return toBedrockEulerDegrees(held[0], held[1], held[2], held[3]);
    }

    /**
     * Computes the Bedrock {@code rightitem} bone animation position (in pixels) of a
     * {@code minecraft:hand_equipped} 2D item's center under Bedrock's pre-1.9
     * {@code RenderBiped} + {@code ItemRenderer} transform chain.
     */
    public static Vector3f bedrockLegacyHandheldPositionPixels(
            float bipedOffsetYBlocks,
            float bipedScale,
            float bipedRxDeg,
            float bipedRyDeg,
            float itemOffsetYBlocks,
            float itemScale,
            float itemRyDeg,
            float itemRzDeg,
            float quadOffsetXBlocks,
            float quadOffsetYBlocks,
            float quadCenterZBlocks
    ) {
        double[] p = new double[]{
                (double) quadOffsetXBlocks + 0.5,
                (double) quadOffsetYBlocks + 0.5,
                quadCenterZBlocks
        };
        double[] itemRot = mulDoubleQuat(
                axisDegDouble(itemRyDeg, 0.0, 1.0, 0.0),
                axisDegDouble(itemRzDeg, 0.0, 0.0, 1.0)
        );
        p = rotateDoubleQuatArray(itemRot, p);
        p[0] *= itemScale;
        p[1] = p[1] * itemScale + itemOffsetYBlocks;
        p[2] *= itemScale;

        double[] bipedRot = mulDoubleQuat(
                OUTER_ITEM_DISPLAY_Y180,
                mulDoubleQuat(axisDegDouble(bipedRxDeg, 1.0, 0.0, 0.0), axisDegDouble(bipedRyDeg, 0.0, 1.0, 0.0))
        );
        p = rotateDoubleQuatArray(bipedRot, p);
        Vector3f worldPixels = Vector3f.from(
                (float) snapNearZero(p[0] * bipedScale * 16.0),
                (float) snapNearZero((p[1] * bipedScale - bipedOffsetYBlocks) * 16.0),
                (float) snapNearZero(p[2] * bipedScale * 16.0)
        );
        return worldToBedrockPosition(worldPixels);
    }

    /**
     * Computes Bedrock's effective {@code rightitem} third-person rotation in entity bone Euler degrees
     * for blocks under Bedrock's pre-1.9 {@code RenderBiped} chain: {@code Ry(180) * Rx(-bipedRx) * Ry(bipedRy)}.
     */
    public static Vector3f bedrockLegacyBlockEulerDegrees(float bipedRxDeg, float bipedRyDeg) {
        double[] held = mulDoubleQuat(
                mulDoubleQuat(OUTER_ITEM_DISPLAY_Y180, axisDegDouble(-bipedRxDeg, 1.0, 0.0, 0.0)),
                axisDegDouble(bipedRyDeg, 0.0, 1.0, 0.0)
        );
        return toBedrockEulerDegrees(held[0], held[1], held[2], held[3]);
    }

    /**
     * Computes the Bedrock {@code rightitem} bone animation position (in pixels) of a block's
     * center under Bedrock's pre-1.9 {@code RenderBiped} translation in legacy Y-down model coordinates.
     */
    public static Vector3f bedrockLegacyBlockPositionPixels(float bipedOffsetYBlocks, float bipedOffsetZBlocks) {
        Vector3f worldPixels = Vector3f.from(
                0.0f,
                (float) snapNearZero(-bipedOffsetYBlocks * 16.0),
                (float) snapNearZero(-bipedOffsetZBlocks * 16.0)
        );
        return worldToBedrockPosition(worldPixels);
    }

    private static double[] fromBedrockEulerDouble(Vector3f euler) {
        return mulDoubleQuat(
                mulDoubleQuat(
                        axisDegDouble(-euler.getZ(), 0.0, 0.0, 1.0),
                        axisDegDouble(-euler.getY(), 0.0, 1.0, 0.0)
                ),
                axisDegDouble(euler.getX(), 1.0, 0.0, 0.0)
        );
    }

    private static Vector3f toBedrockEulerDegrees(double x, double y, double z, double w) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Double.isFinite(w)) {
            return Vector3f.ZERO;
        }
        double normSq = x * x + y * y + z * z + w * w;
        if (normSq < ZERO_SNAP) {
            return Vector3f.ZERO;
        }
        double invNorm = 1.0 / Math.sqrt(normSq);
        x *= invNorm;
        y *= invNorm;
        z *= invNorm;
        w *= invNorm;

        // Decompose R(q) = Rz(psi) * Ry(theta) * Rx(phi).
        // Element R[2][0] = -sin(theta) = 2*(x*z - w*y) => sin(theta) = 2*(w*y - x*z).
        double sinTheta = Math.max(-1.0, Math.min(1.0, 2.0 * (w * y - x * z)));
        double theta;
        double phi;
        double psi;
        if (Math.abs(sinTheta) < GIMBAL_LOCK_THRESHOLD) {
            theta = Math.asin(sinTheta);
            phi = Math.atan2(2.0 * (w * x + y * z), 1.0 - 2.0 * (x * x + y * y));
            psi = Math.atan2(2.0 * (w * z + x * y), 1.0 - 2.0 * (y * y + z * z));
        } else {
            // Gimbal lock: Rz(psi) * Ry(+-90) * Rx(phi) depends on one combined angle; fix phi = 0.
            theta = Math.copySign(Math.PI * 0.5, sinTheta);
            phi = 0.0;
            psi = Math.atan2(2.0 * (w * z - x * y), 1.0 - 2.0 * (x * x + z * z));
        }

        return Vector3f.from(
                normalizeDegrees((float) Math.toDegrees(snapNearZero(phi))),
                normalizeDegrees(-(float) Math.toDegrees(snapNearZero(theta))),
                normalizeDegrees(-(float) Math.toDegrees(snapNearZero(psi)))
        );
    }

    private static double[] fromJavaEulerXYZDouble(double rxDeg, double ryDeg, double rzDeg) {
        return mulDoubleQuat(
                mulDoubleQuat(axisDegDouble(rxDeg, 1.0, 0.0, 0.0), axisDegDouble(ryDeg, 0.0, 1.0, 0.0)),
                axisDegDouble(rzDeg, 0.0, 0.0, 1.0)
        );
    }

    private static double[] axisDegDouble(double deg, double ax, double ay, double az) {
        double half = Math.toRadians(deg) * 0.5;
        double s = Math.sin(half);
        return new double[]{ax * s, ay * s, az * s, Math.cos(half)};
    }

    private static double[] mulDoubleQuat(double[] a, double[] b) {
        return new double[]{
                a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1],
                a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
                a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3],
                a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]
        };
    }

    private static Quaternionf toQuaternionf(double[] q) {
        return Quaternionf.from(
                (float) snapNearZero(q[0]),
                (float) snapNearZero(q[1]),
                (float) snapNearZero(q[2]),
                (float) snapNearZero(q[3])
        );
    }

    private static Vector3f rotateDoubleQuat(double[] q, Vector3f v) {
        double[] r = rotateDoubleQuatArray(q, new double[]{v.getX(), v.getY(), v.getZ()});
        return Vector3f.from((float) snapNearZero(r[0]), (float) snapNearZero(r[1]), (float) snapNearZero(r[2]));
    }

    private static double[] rotateDoubleQuatArray(double[] q, double[] v) {
        double[] vq = new double[]{v[0], v[1], v[2], 0.0};
        double[] qc = new double[]{-q[0], -q[1], -q[2], q[3]};
        double[] r = mulDoubleQuat(mulDoubleQuat(q, vq), qc);
        return new double[]{r[0], r[1], r[2]};
    }

    private static double snapNearZero(double value) {
        return Math.abs(value) < ZERO_SNAP ? 0.0 : value;
    }
}
