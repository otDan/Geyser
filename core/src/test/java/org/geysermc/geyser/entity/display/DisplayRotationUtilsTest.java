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
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class DisplayRotationUtilsTest {

    @Test
    void normalizeDegreesWrapsAndSanitizes() {
        assertEquals(0.0f, DisplayRotationUtils.normalizeDegrees(Float.NaN));
        assertEquals(0.0f, DisplayRotationUtils.normalizeDegrees(Float.POSITIVE_INFINITY));
        assertEquals(0.0f, DisplayRotationUtils.normalizeDegrees(-0.0f));
        assertEquals(180.0f, DisplayRotationUtils.normalizeDegrees(-180.0f));
        assertEquals(-90.0f, DisplayRotationUtils.normalizeDegrees(270.0f));
        assertEquals(5.0f, DisplayRotationUtils.normalizeDegrees(725.0f), 1e-4f);
    }

    @Test
    void normalizeQuaternionHandlesDegenerateInputsAndCanonicalizesHemisphere() {
        assertEquals(Quaternionf.IDENTITY, DisplayRotationUtils.normalizeQuaternion(null));
        assertEquals(Quaternionf.IDENTITY, DisplayRotationUtils.normalizeQuaternion(Quaternionf.from(0.0f, 0.0f, 0.0f, 0.0f)));
        assertEquals(Quaternionf.IDENTITY, DisplayRotationUtils.normalizeQuaternion(Quaternionf.from(Float.NaN, 0.0f, 0.0f, 1.0f)));

        Quaternionf scaledNegativeW = Quaternionf.fromAngleDegAxis(90.0f, 0.0f, 1.0f, 0.0f).mul(-3.0f);
        Quaternionf unit = DisplayRotationUtils.normalizeQuaternion(scaledNegativeW);
        float normSq = unit.getX() * unit.getX() + unit.getY() * unit.getY()
                + unit.getZ() * unit.getZ() + unit.getW() * unit.getW();
        assertEquals(1.0f, normSq, 1e-5f);
        assertEquals(unit.getW(), Math.abs(unit.getW()), 1e-6f);
        double reconstructedW = Math.sqrt(Math.max(0.0, 1.0
                - unit.getX() * unit.getX() - unit.getY() * unit.getY() - unit.getZ() * unit.getZ()));
        assertEquals(unit.getW(), reconstructedW, 1e-5f);
    }

    @Test
    void bedrockEulerRoundTripMatchesWorldRotationsIncludingGimbalLock() {
        assertVec(Vector3f.ZERO, DisplayRotationUtils.toBedrockEulerDegrees(null), 1e-4f);
        assertVec(Vector3f.ZERO, DisplayRotationUtils.toBedrockEulerDegrees(Quaternionf.from(Float.NaN, 0.0f, 0.0f, 1.0f)), 1e-4f);

        Quaternionf[] samples = {
                Quaternionf.fromAngleDegAxis(90.0f, 1.0f, 0.0f, 0.0f),
                Quaternionf.fromAngleDegAxis(-45.0f, 0.0f, 1.0f, 0.0f),
                Quaternionf.fromAngleDegAxis(90.0f, 0.0f, 1.0f, 0.0f).mul(Quaternionf.fromAngleDegAxis(37.0f, 1.0f, 0.0f, 0.0f)),
                Quaternionf.fromAngleDegAxis(-90.0f, 0.0f, 1.0f, 0.0f).mul(Quaternionf.fromAngleDegAxis(-64.0f, 1.0f, 0.0f, 0.0f)),
                Quaternionf.fromAngleDegAxis(63.0f, 0.3f, 0.7f, -0.4f).mul(2.5f)
        };
        Vector3f probe = Vector3f.from(0.31f, -0.77f, 0.56f);
        for (Quaternionf q : samples) {
            Vector3f euler = DisplayRotationUtils.toBedrockEulerDegrees(q);
            Quaternionf reconstructed = DisplayRotationUtils.fromBedrockEulerDegrees(euler);
            assertVec(q.normalize().rotate(probe), reconstructed.rotate(probe), 1e-3f);

            Quaternionf inverse = DisplayRotationUtils.fromBedrockEulerDegrees(DisplayRotationUtils.inverseBedrockEulerDegrees(euler));
            assertVec(probe, inverse.mul(reconstructed).rotate(probe), 1e-3f);
        }
    }

    @Test
    void javaEulerAndCoordinateHelpersMatchConventions() {
        assertVec(Vector3f.from(1.0f, 0.0f, 0.0f),
                DisplayRotationUtils.fromJavaEulerXYZDegrees(90.0f, 90.0f, 0.0f).rotate(Vector3f.UNIT_Z), 1e-4f);
        assertVec(Vector3f.from(-1.0f, 2.0f, -3.0f),
                DisplayRotationUtils.composeJavaItemDisplayTranslation(Vector3f.from(1.0f, 2.0f, 3.0f)), 1e-5f);
        assertVec(Vector3f.from(1.0f, 2.0f, -3.0f),
                DisplayRotationUtils.worldToBedrockPosition(Vector3f.from(1.0f, 2.0f, 3.0f)), 1e-5f);
    }

    private static void assertVec(Vector3f expected, Vector3f actual, float eps) {
        assertEquals(expected.getX(), actual.getX(), eps);
        assertEquals(expected.getY(), actual.getY(), eps);
        assertEquals(expected.getZ(), actual.getZ(), eps);
    }
}
