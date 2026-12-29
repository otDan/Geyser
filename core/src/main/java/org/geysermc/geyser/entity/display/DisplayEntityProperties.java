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
import org.geysermc.geyser.GeyserImpl;
import org.geysermc.geyser.api.entity.custom.CustomEntityDefinition;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineEntitiesEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineEntityPropertiesEvent;
import org.geysermc.geyser.api.util.Identifier;
import org.geysermc.geyser.entity.BedrockEntityDefinition;
import org.geysermc.geyser.entity.properties.GeyserEntityPropertyManager;
import org.geysermc.geyser.entity.properties.type.FloatProperty;
import org.geysermc.geyser.entity.properties.type.IntProperty;
import org.geysermc.geyser.entity.spawn.EntitySpawnContext;
import org.geysermc.geyser.entity.type.DisplayBaseEntity;
import org.geysermc.geyser.registry.Registries;

/**
 * Registers the {@code geyser:display} custom Bedrock entity and its 20 entity properties
 * (backed by {@code GeyserIntegratedPack}) and applies clamped property snapshots.
 * <p>
 * Packed integer properties stay within 19 bits ({@code <= 524,287}) so Bedrock Molang's
 * 32-bit IEEE-754 float evaluator decodes every bit without precision loss and both
 * properties remain below Bedrock's recommended {@code +-1,000,000} integer threshold.
 */
public final class DisplayEntityProperties {
    public static final Identifier DISPLAY_ENTITY_ID = Identifier.of("geyser", "display");

    public static final int MAX_INTERP_SEQ = 8_191;
    public static final int MAX_INTERP_DURATION_TICKS = 4_095;
    public static final int MAX_POS_ROT_DURATION_TICKS = 127;
    public static final int MAX_FLAGS = (MAX_INTERP_SEQ << 6) | (15 << 2) | 3; // 524,287 (19 bits)
    public static final int MAX_DURATIONS = (MAX_POS_ROT_DURATION_TICKS << 12) | MAX_INTERP_DURATION_TICKS; // 524,287 (19 bits)
    public static final float MAX_INTERP_DELAY_SECONDS = 300.0f;
    public static final float SECONDS_PER_TICK = 0.05f;

    private static volatile @Nullable IntProperty flagsProperty;
    private static volatile @Nullable IntProperty durationsProperty;
    private static volatile @Nullable FloatProperty interpDelayProperty;
    private static volatile @Nullable FloatProperty yawProperty;
    private static volatile @Nullable FloatProperty pitchProperty;
    private static volatile @Nullable FloatProperty txProperty;
    private static volatile @Nullable FloatProperty tyProperty;
    private static volatile @Nullable FloatProperty tzProperty;
    private static volatile @Nullable FloatProperty lqxProperty;
    private static volatile @Nullable FloatProperty lqyProperty;
    private static volatile @Nullable FloatProperty lqzProperty;
    private static volatile @Nullable FloatProperty sxProperty;
    private static volatile @Nullable FloatProperty syProperty;
    private static volatile @Nullable FloatProperty szProperty;
    private static volatile @Nullable FloatProperty rqxProperty;
    private static volatile @Nullable FloatProperty rqyProperty;
    private static volatile @Nullable FloatProperty rqzProperty;
    private static volatile @Nullable FloatProperty ctxTxProperty;
    private static volatile @Nullable FloatProperty ctxTyProperty;
    private static volatile @Nullable FloatProperty ctxTzProperty;

    private DisplayEntityProperties() {
    }

    public static void registerEntity(GeyserDefineEntitiesEvent event) {
        if (!GeyserImpl.getInstance().config().gameplay().enableIntegratedPack()) {
            return;
        }
        if (Registries.BEDROCK_ENTITY_DEFINITIONS.get(DISPLAY_ENTITY_ID) == null) {
            event.register(CustomEntityDefinition.of(DISPLAY_ENTITY_ID));
        }
    }

    public static void registerProperties(GeyserDefineEntityPropertiesEvent event) {
        if (!GeyserImpl.getInstance().config().gameplay().enableIntegratedPack()) {
            return;
        }
        if (Registries.BEDROCK_ENTITY_DEFINITIONS.get(DISPLAY_ENTITY_ID) == null) {
            return;
        }

        // Bedrock caps custom entity definitions at 32 properties; 20 registered leaves 12 slots free.
        flagsProperty = (IntProperty) event.registerIntegerProperty(DISPLAY_ENTITY_ID, id("flags"), 0, MAX_FLAGS, 0);
        durationsProperty = (IntProperty) event.registerIntegerProperty(DISPLAY_ENTITY_ID, id("durations"), 0, MAX_DURATIONS, 0);
        interpDelayProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("interp_delay"), -MAX_INTERP_DELAY_SECONDS, MAX_INTERP_DELAY_SECONDS, 0.0f);
        yawProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("yaw"), -360.0f, 360.0f, 0.0f);
        pitchProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("pitch"), -180.0f, 180.0f, 0.0f);
        txProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("tx"), -1000.0f, 1000.0f, 0.0f);
        tyProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("ty"), -1000.0f, 1000.0f, 0.0f);
        tzProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("tz"), -1000.0f, 1000.0f, 0.0f);
        lqxProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("lqx"), -1.0f, 1.0f, 0.0f);
        lqyProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("lqy"), -1.0f, 1.0f, 0.0f);
        lqzProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("lqz"), -1.0f, 1.0f, 0.0f);
        sxProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("sx"), -1000.0f, 1000.0f, 1.0f);
        syProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("sy"), -1000.0f, 1000.0f, 1.0f);
        szProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("sz"), -1000.0f, 1000.0f, 1.0f);
        rqxProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("rqx"), -1.0f, 1.0f, 0.0f);
        rqyProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("rqy"), -1.0f, 1.0f, 0.0f);
        rqzProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("rqz"), -1.0f, 1.0f, 0.0f);
        ctxTxProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("ctx_tx"), -100.0f, 100.0f, 0.0f);
        ctxTyProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("ctx_ty"), -100.0f, 100.0f, 0.0f);
        ctxTzProperty = (FloatProperty) event.registerFloatProperty(DISPLAY_ENTITY_ID, id("ctx_tz"), -100.0f, 100.0f, 0.0f);
    }

    public static boolean isAvailable() {
        BedrockEntityDefinition definition = Registries.BEDROCK_ENTITY_DEFINITIONS.get(DISPLAY_ENTITY_ID);
        return definition != null
                && !definition.registeredProperties().isEmpty()
                && flagsProperty != null
                && durationsProperty != null
                && ctxTzProperty != null;
    }

    public static boolean isCustomDisplay(@Nullable BedrockEntityDefinition definition) {
        return definition != null && DISPLAY_ENTITY_ID.equals(definition.identifier());
    }

    /**
     * Upgrades the spawn context from its vanilla fallback definition to {@code geyser:display}
     * when the integrated pack is active for the session and no extension overrode the entity
     * definition during {@code ServerSpawnEntityEvent}.
     */
    public static EntitySpawnContext resolveContext(EntitySpawnContext context, BedrockEntityDefinition fallback) {
        if (context.bedrockEntityDefinition() != fallback
                || !context.session().integratedPackActive()
                || !isAvailable()) {
            return context;
        }
        BedrockEntityDefinition customDefinition = Registries.BEDROCK_ENTITY_DEFINITIONS.get(DISPLAY_ENTITY_ID);
        if (customDefinition == null) {
            return context;
        }
        context.bedrockEntityDefinition(customDefinition);
        return context;
    }

    /**
     * Packs {@code billboard} (2 bits), {@code itemPose} (4 bits), and {@code interpSeq} (13 bits)
     * into a single 19-bit integer for {@code geyser:flags}.
     */
    public static int packFlags(DisplayBaseEntity.Billboard billboard, DisplayItemPose itemPose, int interpSeq) {
        int bb = Math.max(0, Math.min(3, billboard.ordinal()));
        int pose = Math.max(0, Math.min(15, itemPose.id()));
        int seq = Math.max(0, Math.min(MAX_INTERP_SEQ, interpSeq));
        return bb | (pose << 2) | (seq << 6);
    }

    /**
     * Packs transformation interpolation duration (12 bits, ticks) and position/rotation
     * interpolation duration (7 bits, ticks; vanilla Java caps {@code teleport_duration} at 59)
     * into a single 19-bit integer for {@code geyser:durations}.
     */
    public static int packDurations(int interpDurationTicks, int posRotDurationTicks) {
        int interp = Math.max(0, Math.min(MAX_INTERP_DURATION_TICKS, interpDurationTicks));
        int posRot = Math.max(0, Math.min(MAX_POS_ROT_DURATION_TICKS, posRotDurationTicks));
        return interp | (posRot << 12);
    }

    /**
     * Applies the full 20-property snapshot for {@code geyser:display}, folding the uniform context
     * scale into {@code scale} and the context rotation into {@code rightRotation}.
     */
    public static void applyProperties(
            GeyserEntityPropertyManager manager,
            DisplayBaseEntity.Billboard billboard,
            float yaw,
            float pitch,
            Vector3f translation,
            Quaternionf leftRotation,
            Vector3f scale,
            Quaternionf rightRotation,
            DisplayTransform.PostTransform innerTransform,
            DisplayItemPose itemPose,
            int interpDurationTicks,
            float interpDelaySeconds,
            int interpSeq,
            int posRotDurationTicks
    ) {
        applyInt(manager, flagsProperty, packFlags(billboard, itemPose, interpSeq));
        applyInt(manager, durationsProperty, packDurations(interpDurationTicks, posRotDurationTicks));
        applyFloat(manager, interpDelayProperty, interpDelaySeconds);

        applyFloat(manager, yawProperty, DisplayRotationUtils.normalizeDegrees(yaw));
        applyFloat(manager, pitchProperty, DisplayRotationUtils.normalizeDegrees(pitch));

        applyFloat(manager, txProperty, translation.getX());
        applyFloat(manager, tyProperty, translation.getY());
        applyFloat(manager, tzProperty, translation.getZ());

        Quaternionf leftUnit = DisplayRotationUtils.normalizeQuaternion(leftRotation);
        applyFloat(manager, lqxProperty, leftUnit.getX());
        applyFloat(manager, lqyProperty, leftUnit.getY());
        applyFloat(manager, lqzProperty, leftUnit.getZ());

        float ctxScale = innerTransform.scale();
        applyFloat(manager, sxProperty, scale.getX() * ctxScale);
        applyFloat(manager, syProperty, scale.getY() * ctxScale);
        applyFloat(manager, szProperty, scale.getZ() * ctxScale);

        Quaternionf rightUnit = DisplayRotationUtils.normalizeQuaternion(
                DisplayRotationUtils.normalizeQuaternion(rightRotation).mul(innerTransform.rotation())
        );
        applyFloat(manager, rqxProperty, rightUnit.getX());
        applyFloat(manager, rqyProperty, rightUnit.getY());
        applyFloat(manager, rqzProperty, rightUnit.getZ());

        Vector3f postTrans = innerTransform.postRotationTranslation();
        applyFloat(manager, ctxTxProperty, postTrans.getX());
        applyFloat(manager, ctxTyProperty, postTrans.getY());
        applyFloat(manager, ctxTzProperty, postTrans.getZ());
    }

    private static Identifier id(String name) {
        return Identifier.of("geyser", name);
    }

    private static void applyFloat(GeyserEntityPropertyManager manager, @Nullable FloatProperty property, float value) {
        if (property != null) {
            float safe = Float.isFinite(value) ? Math.max(property.min(), Math.min(property.max(), value)) : 0.0f;
            property.apply(manager, safe == 0.0f ? 0.0f : safe);
        }
    }

    private static void applyInt(GeyserEntityPropertyManager manager, @Nullable IntProperty property, int value) {
        if (property != null) {
            int safe = Math.max(property.min(), Math.min(property.max(), value));
            property.apply(manager, safe);
        }
    }
}
