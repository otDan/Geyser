/*
 * Copyright (c) 2024-2026 GeyserMC. http://geysermc.org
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

package org.geysermc.geyser.entity.type;

import lombok.Getter;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.cloudburstmc.math.imaginary.Quaternionf;
import org.cloudburstmc.math.vector.Vector3f;
import org.geysermc.geyser.entity.spawn.EntitySpawnContext;
import org.geysermc.geyser.util.EntityUtils;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.EntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.type.ByteEntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.type.FloatEntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.type.IntEntityMetadata;

import java.util.Objects;

@Getter
public class DisplayBaseEntity extends Entity {
    protected static final float DEFAULT_VIEW_RANGE_DISTANCE = 64.0f;

    private int interpolationDelay = 0;

    private int transformationInterpolationDuration = 0;

    private int posRotInterpolationDuration = 0;

    private @NonNull Vector3f baseTranslation = Vector3f.ZERO;

    private @NonNull Vector3f baseScale = Vector3f.ONE;

    private @NonNull Quaternionf leftRotation = Quaternionf.IDENTITY;

    private @NonNull Quaternionf rightRotation = Quaternionf.IDENTITY;

    private @NonNull Billboard billboard = Billboard.FIXED;

    private float viewDistance = 1.0f;

    private float shadowRadius = 0.0f;

    private float shadowStrength = 1.0f;

    private boolean displayDataDirty = false;

    public DisplayBaseEntity(EntitySpawnContext context) {
        super(context);
    }

    public void setInterpolationDelay(IntEntityMetadata delayMeta) {
        // Re-sending the same delay value still starts a new interpolation window on Java.
        this.interpolationDelay = delayMeta.getPrimitiveValue();
        onInterpolationDelayChanged(this.interpolationDelay);
    }

    public void setTransformationInterpolationDuration(IntEntityMetadata durationMeta) {
        int clamped = Math.max(0, durationMeta.getPrimitiveValue());
        if (this.transformationInterpolationDuration == clamped) {
            return;
        }
        this.transformationInterpolationDuration = clamped;
        onInterpolationDurationChanged();
    }

    public void setPosRotInterpolationDuration(IntEntityMetadata durationMeta) {
        int clamped = Math.max(0, durationMeta.getPrimitiveValue());
        if (this.posRotInterpolationDuration == clamped) {
            return;
        }
        this.posRotInterpolationDuration = clamped;
        onInterpolationDurationChanged();
    }

    public void setTranslation(EntityMetadata<Vector3f, ?> translationMeta) {
        Vector3f oldTranslation = this.baseTranslation;
        this.baseTranslation = translationMeta.getValue() == null ? Vector3f.ZERO : translationMeta.getValue();

        // If translations are the same, don't update
        if (Objects.equals(oldTranslation, this.baseTranslation)) {
            return;
        }

        onTranslationChanged();
        setDisplayDataDirty();
    }

    public void setScale(EntityMetadata<Vector3f, ?> metadata) {
        Vector3f newScale = metadata.getValue() == null ? Vector3f.ONE : metadata.getValue();
        if (Objects.equals(this.baseScale, newScale)) {
            return;
        }
        this.baseScale = newScale;
        setDisplayDataDirty();
        onScaleChanged();
    }

    public void setLeftRotation(EntityMetadata<Quaternionf, ?> metadata) {
        Quaternionf newRotation = metadata.getValue() == null ? Quaternionf.IDENTITY : metadata.getValue();
        if (Objects.equals(this.leftRotation, newRotation)) {
            return;
        }
        this.leftRotation = newRotation;
        setDisplayDataDirty();
        onRotationChanged();
    }

    public void setRightRotation(EntityMetadata<Quaternionf, ?> metadata) {
        Quaternionf newRotation = metadata.getValue() == null ? Quaternionf.IDENTITY : metadata.getValue();
        if (Objects.equals(this.rightRotation, newRotation)) {
            return;
        }
        this.rightRotation = newRotation;
        setDisplayDataDirty();
        onRotationChanged();
    }

    public void setBillboard(ByteEntityMetadata metadata) {
        Billboard newBillboard = Billboard.getById(metadata.getPrimitiveValue());
        if (this.billboard == newBillboard) {
            return;
        }
        this.billboard = newBillboard;
        setDisplayDataDirty();
        onBillboardChanged();
    }

    public void setViewDistance(FloatEntityMetadata metadata) {
        float newViewDistance = metadata.getPrimitiveValue();
        if (Float.compare(this.viewDistance, newViewDistance) == 0) {
            return;
        }
        this.viewDistance = newViewDistance;
        setDisplayDataDirty();
        onViewDistanceChanged();
    }

    public void setShadowRadius(FloatEntityMetadata shadowRadiusMeta) {
        float value = shadowRadiusMeta.getPrimitiveValue();
        if (Float.compare(this.shadowRadius, value) == 0) {
            return;
        }
        this.shadowRadius = value;
        onShadowChanged();
    }

    public void setShadowStrength(FloatEntityMetadata shadowStrengthMeta) {
        float value = shadowStrengthMeta.getPrimitiveValue();
        if (Float.compare(this.shadowStrength, value) == 0) {
            return;
        }
        this.shadowStrength = value;
        onShadowChanged();
    }

    protected void onInterpolationDelayChanged(int delayTicks) {
    }

    protected void onInterpolationDurationChanged() {
    }

    protected void onTranslationChanged() {
        if (this.vehicle == null) {
            this.setRiderSeatPosition(this.baseTranslation);
            this.moveAbsoluteRaw(position, yaw, pitch, headYaw, onGround, true);
        } else {
            EntityUtils.updateMountOffset(this, this.vehicle, true, true, 0, 1);
            this.updateBedrockMetadata();
        }
    }

    protected void onScaleChanged() {
    }

    protected void onRotationChanged() {
    }

    protected void onBillboardChanged() {
    }

    protected void onViewDistanceChanged() {
    }

    protected void onShadowChanged() {
    }

    @Override
    public Vector3f bedrockPosition() {
        return super.bedrockPosition().add(baseTranslation);
    }

    public void setDisplayDataDirty() {
        displayDataDirty = true;
    }

    protected void clearDisplayDataDirty() {
        displayDataDirty = false;
    }

    public enum Billboard {
        FIXED,
        VERTICAL,
        HORIZONTAL,
        CENTER;

        // To prevent an array being created all the time
        public static final Billboard[] VALUES = values();

        public static Billboard getById(int id) {
            return id < 0 || id >= VALUES.length ? Billboard.FIXED : VALUES[id];
        }
    }
}
