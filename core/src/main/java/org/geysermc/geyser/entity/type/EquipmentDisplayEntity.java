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

package org.geysermc.geyser.entity.type;

import lombok.Getter;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerId;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.cloudburstmc.protocol.bedrock.packet.AddEntityPacket;
import org.cloudburstmc.protocol.bedrock.packet.MobEquipmentPacket;
import org.geysermc.geyser.entity.display.DisplayEntityProperties;
import org.geysermc.geyser.entity.display.DisplayItemPose;
import org.geysermc.geyser.entity.display.DisplayShadow;
import org.geysermc.geyser.entity.display.DisplayTransform;
import org.geysermc.geyser.entity.spawn.EntitySpawnContext;
import org.geysermc.geyser.entity.type.player.SessionPlayerEntity;
import org.geysermc.geyser.impl.entity.HitboxImpl;

import java.util.Objects;

/**
 * Shared base for {@link ItemDisplayEntity} and {@link BlockDisplayEntity}.
 * <p>
 * When {@code GeyserIntegratedPack} is active, renders the item or block through the custom
 * {@code geyser:display} entity's {@code rightitem} slot with entity-property transforms,
 * client-side SLERP interpolation, smooth multi-tick {@code teleport_duration} stepping,
 * ground shadows, and {@code view_range} culling.
 * Falls back cleanly to a vanilla Bedrock entity when the integrated pack is unavailable.
 */
public abstract class EquipmentDisplayEntity extends DisplayBaseEntity implements Tickable {
    private static final long NANOS_PER_TICK = 50_000_000L;

    protected ItemData displayedItem = ItemData.AIR;

    @Getter
    private float displayYaw;
    @Getter
    private float displayPitch;

    private Vector3f shownPosition;
    private int positionStepsLeft;

    private long interpolationStartNanos = Long.MIN_VALUE;
    private boolean startInterpolationTriggered;
    private int interpolationSeq;
    private int effectiveInterpDurationTicks;
    private float effectiveInterpDelaySeconds;

    private boolean displayPropertiesDirty;
    private boolean transformDirty;
    private boolean innerTransformDirty;
    private boolean shadowDirty;
    private boolean metadataBatchPending;
    private boolean receivedInitialMetadata;
    private boolean javaInvisible;
    private int lastShadowVariant;
    private int lastShadowMarkVariant;

    private boolean spawnedOnce;
    private boolean culledByViewRange;

    protected EquipmentDisplayEntity(EntitySpawnContext context) {
        super(context);
        this.displayYaw = context.yaw();
        this.displayPitch = context.pitch();
        this.shownPosition = context.position();
        if (usesCustomDisplayEntity()) {
            super.setYaw(0.0f);
            super.setPitch(0.0f);
            super.setHeadYaw(0.0f);
        }
    }

    protected abstract DisplayTransform.PostTransform currentInnerTransform();

    protected abstract DisplayItemPose currentItemPose();

    protected boolean usesCustomDisplayEntity() {
        return propertyManager != null && DisplayEntityProperties.isCustomDisplay(bedrockDefinition);
    }

    @Override
    protected void initializeMetadata() {
        super.initializeMetadata();
        if (usesCustomDisplayEntity()) {
            scale = 1.0f;
            lastShadowVariant = 0;
            lastShadowMarkVariant = 0;
            metadata.put(EntityDataTypes.SCALE, 1.0f);
            metadata.put(EntityDataTypes.WIDTH, 0.0f);
            metadata.put(EntityDataTypes.HEIGHT, 0.0f);
            metadata.put(EntityDataTypes.HITBOX, HitboxImpl.DISABLED);
            metadata.put(EntityDataTypes.VARIANT, 0);
            metadata.put(EntityDataTypes.MARK_VARIANT, 0);
            // Keep the carrier geometry (ground shadow quad) hidden until an active shadow is resolved;
            // Bedrock still renders items equipped to the rightitem bone while INVISIBLE is set.
            setFlag(EntityFlag.INVISIBLE, true);
            setFlag(EntityFlag.HAS_COLLISION, false);
            setFlag(EntityFlag.HAS_GRAVITY, false);
            setFlag(EntityFlag.CAN_SHOW_NAME, false);
            setFlag(EntityFlag.HIDDEN_WHEN_INVISIBLE, false);
            setFlag(EntityFlag.NO_AI, true);
        }
    }

    @Override
    public void addAdditionalSpawnData(AddEntityPacket addEntityPacket) {
        super.addAdditionalSpawnData(addEntityPacket);
        if (usesCustomDisplayEntity()) {
            addEntityPacket.getMetadata().remove(EntityDataTypes.COLOR);
        }
    }

    @Override
    protected Vector3f spawnPosition(Vector3f packetPosition) {
        Vector3f resolved = super.spawnPosition(packetPosition);
        if (usesCustomDisplayEntity()) {
            shownPosition = resolved;
        }
        return resolved;
    }

    @Override
    protected void setInvisible(boolean value) {
        if (usesCustomDisplayEntity()) {
            if (this.javaInvisible == value) {
                return;
            }
            this.javaInvisible = value;
            // On Java, Display entities remain visible when INVISIBLE is set, but their ground shadow is suppressed.
            markShadowDirty();
            return;
        }
        super.setInvisible(value);
    }

    @Override
    public float getYaw() {
        return usesCustomDisplayEntity() ? displayYaw : super.getYaw();
    }

    @Override
    public float getPitch() {
        return usesCustomDisplayEntity() ? displayPitch : super.getPitch();
    }

    @Override
    public Vector3f bedrockPosition() {
        if (usesCustomDisplayEntity()) {
            // The translate bone owns baseTranslation in geyser:display; shownPosition tracks
            // multi-tick teleport_duration stepping.
            return shownPosition != null ? shownPosition : position;
        }
        return super.bedrockPosition();
    }

    @Override
    public Vector3f bedrockRotation() {
        return usesCustomDisplayEntity() ? Vector3f.ZERO : super.bedrockRotation();
    }

    @Override
    public void updateHeadLookRotation(float headYaw) {
        if (usesCustomDisplayEntity()) {
            return;
        }
        super.updateHeadLookRotation(headYaw);
    }

    @Override
    public void setVehicle(Entity vehicle) {
        if (usesCustomDisplayEntity() && vehicle == null && this.vehicle != null) {
            // Dismount moves start from the mount's current location rather than the pre-ride position.
            shownPosition = this.vehicle.position();
            positionStepsLeft = 0;
        }
        super.setVehicle(vehicle);
    }

    @Override
    public void moveRelativeRaw(double relX, double relY, double relZ, float yaw, float pitch, float headYaw, boolean isOnGround) {
        if (!usesCustomDisplayEntity()) {
            super.moveRelativeRaw(relX, relY, relZ, yaw, pitch, headYaw, isOnGround);
            return;
        }
        moveAbsoluteRaw(position.add(relX, relY, relZ), yaw, pitch, headYaw, isOnGround, false);
    }

    @Override
    public void moveAbsoluteRaw(Vector3f position, float yaw, float pitch, float headYaw, boolean isOnGround, boolean teleported) {
        if (!usesCustomDisplayEntity()) {
            super.moveAbsoluteRaw(position, yaw, pitch, headYaw, isOnGround, teleported);
            return;
        }
        boolean posChanged = !Objects.equals(this.position, position)
                || (positionStepsLeft == 0 && !Objects.equals(position, shownPosition));
        boolean rotChanged = Float.compare(this.displayYaw, yaw) != 0 || Float.compare(this.displayPitch, pitch) != 0;
        boolean groundChanged = isOnGround != this.onGround;
        this.displayYaw = yaw;
        this.displayPitch = pitch;
        super.setYaw(0.0f);
        super.setPitch(0.0f);
        super.setHeadYaw(0.0f);
        setOnGround(isOnGround);

        if (posChanged) {
            setPosition(position);
            if (!valid) {
                shownPosition = position;
                positionStepsLeft = 0;
            } else {
                int posRotDur = getPosRotInterpolationDuration();
                // Bedrock always smooths non-teleported moves over 3 ticks, so longer teleport_durations
                // are stepped evenly over (duration - 2) ticks; far teleports (>64 blocks) snap immediately.
                positionStepsLeft = (teleported || posRotDur <= 0) ? 1 : Math.max(1, posRotDur - 2);
                if (positionStepsLeft == 1) {
                    stepPosition(teleported || posRotDur <= 0);
                }
            }
        } else if (groundChanged && valid) {
            super.moveAbsoluteRaw(position, 0.0f, 0.0f, 0.0f, isOnGround, false);
        }

        boolean shadowChanged = posChanged && updateShadowMetadata();
        if (rotChanged) {
            displayPropertiesDirty = true;
            if (valid) {
                updateBedrockMetadata();
            }
        } else if (shadowChanged && valid) {
            updateBedrockMetadata();
        }
    }

    @Override
    public void spawnEntity() {
        spawnedOnce = true;
        float viewRange = getViewDistance();
        if (!Float.isFinite(viewRange) || viewRange <= 0.0f || (viewRange < 1.0f && !isWithinViewRange())) {
            culledByViewRange = true;
            return;
        }
        culledByViewRange = false;
        spawnToBedrock();
    }

    @Override
    public void despawnEntity() {
        culledByViewRange = false;
        spawnedOnce = false;
        positionStepsLeft = 0;
        super.despawnEntity();
    }

    @Override
    public void updateBedrockMetadata() {
        if (!isValid()) {
            return;
        }

        if (usesCustomDisplayEntity()) {
            if (displayPropertiesDirty) {
                if (transformDirty) {
                    advanceInterpolationTiming();
                } else if (innerTransformDirty) {
                    advanceInnerTransformTiming();
                }
                if (metadataBatchPending) {
                    receivedInitialMetadata = true;
                    metadataBatchPending = false;
                }
                displayPropertiesDirty = false;
                shadowDirty = false;
                syncCustomDisplayProperties();
            } else if (shadowDirty) {
                if (metadataBatchPending) {
                    receivedInitialMetadata = true;
                    metadataBatchPending = false;
                }
                shadowDirty = false;
                updateShadowMetadata();
            } else if (metadataBatchPending) {
                receivedInitialMetadata = true;
                metadataBatchPending = false;
            }
        }

        super.updateBedrockMetadata();
    }

    @Override
    public void tick() {
        syncViewRangeVisibility();
        if (valid && usesCustomDisplayEntity()) {
            if (positionStepsLeft > 0) {
                stepPosition(false);
            }
            if (hasActiveShadowConfig() && updateShadowMetadata()) {
                updateBedrockMetadata();
            }
        }
    }

    @Override
    protected void onInterpolationDelayChanged(int delayTicks) {
        this.interpolationStartNanos = System.nanoTime() + delayTicks * NANOS_PER_TICK;
        this.startInterpolationTriggered = true;
        if (usesCustomDisplayEntity()) {
            transformDirty = true;
            markDisplayPropertiesDirty();
        }
    }

    @Override
    protected void onInterpolationDurationChanged() {
        markDisplayPropertiesDirty();
    }

    @Override
    protected void onTranslationChanged() {
        if (usesCustomDisplayEntity()) {
            transformDirty = true;
            markDisplayPropertiesDirty();
            return;
        }
        super.onTranslationChanged();
    }

    @Override
    protected void onScaleChanged() {
        if (usesCustomDisplayEntity()) {
            transformDirty = true;
            markDisplayPropertiesDirty();
            return;
        }
        Vector3f scaleVec = getBaseScale();
        float maxScale = Math.max(scaleVec.getX(), Math.max(scaleVec.getY(), scaleVec.getZ()));
        setScale(Float.isFinite(maxScale) ? Math.max(0.0f, maxScale) : 1.0f);
        if (valid) {
            updateBedrockMetadata();
        }
    }

    @Override
    protected void onRotationChanged() {
        if (usesCustomDisplayEntity()) {
            transformDirty = true;
            markDisplayPropertiesDirty();
        }
    }

    @Override
    protected void onBillboardChanged() {
        markDisplayPropertiesDirty();
    }

    @Override
    protected void onViewDistanceChanged() {
        syncViewRangeVisibility();
    }

    @Override
    protected void onShadowChanged() {
        markShadowDirty();
    }

    protected void markDisplayPropertiesDirty() {
        if (usesCustomDisplayEntity()) {
            displayPropertiesDirty = true;
            metadataBatchPending = true;
        }
    }

    /**
     * Marks that the item or display context changed, requiring a new {@code interp_seq}
     * so the client latches the folded context rotation and scale immediately.
     */
    protected void markInnerTransformDirty() {
        if (usesCustomDisplayEntity()) {
            innerTransformDirty = true;
            markDisplayPropertiesDirty();
        }
    }

    protected void markShadowDirty() {
        if (usesCustomDisplayEntity()) {
            shadowDirty = true;
            metadataBatchPending = true;
        }
    }

    protected void updateMainHand() {
        if (!valid) {
            return;
        }
        if (!usesCustomDisplayEntity() && !(this instanceof ItemDisplayEntity)) {
            return;
        }

        MobEquipmentPacket handPacket = new MobEquipmentPacket();
        handPacket.setRuntimeEntityId(geyserId);
        handPacket.setItem(displayedItem);
        handPacket.setHotbarSlot(-1);
        handPacket.setInventorySlot(0);
        handPacket.setContainerId(ContainerId.INVENTORY);
        session.sendUpstreamPacket(handPacket);
    }

    private void stepPosition(boolean snap) {
        Vector3f current = shownPosition != null ? shownPosition : position;
        shownPosition = positionStepsLeft <= 1
                ? position
                : current.add(position.sub(current).div(positionStepsLeft));
        positionStepsLeft = Math.max(0, positionStepsLeft - 1);
        super.moveAbsoluteRaw(position, 0.0f, 0.0f, 0.0f, isOnGround(), snap);
    }

    private void spawnToBedrock() {
        if (usesCustomDisplayEntity()) {
            if (metadataBatchPending) {
                receivedInitialMetadata = true;
            }
            shownPosition = position;
            positionStepsLeft = 0;
            effectiveInterpDurationTicks = 0;
            effectiveInterpDelaySeconds = 0.0f;
            startInterpolationTriggered = false;
            transformDirty = false;
            innerTransformDirty = false;
            displayPropertiesDirty = false;
            shadowDirty = false;
            metadataBatchPending = false;
            initializeMetadata();
            syncCustomDisplayProperties();
        } else {
            initializeMetadata();
        }
        super.spawnEntity();
        updateMainHand();
    }

    private void advanceInterpolationTiming() {
        int durationTicks = getTransformationInterpolationDuration();
        if (!receivedInitialMetadata || durationTicks <= 0) {
            // Match Java Display: the first metadata batch after spawn initializes the render state directly.
            effectiveInterpDurationTicks = 0;
            effectiveInterpDelaySeconds = 0.0f;
        } else if (startInterpolationTriggered) {
            effectiveInterpDurationTicks = durationTicks;
            effectiveInterpDelaySeconds = getInterpolationDelay() * DisplayEntityProperties.SECONDS_PER_TICK;
        } else if (interpolationStartNanos != Long.MIN_VALUE) {
            double durSec = durationTicks * (double) DisplayEntityProperties.SECONDS_PER_TICK;
            double elapsedSec = (System.nanoTime() - interpolationStartNanos) * 1e-9;
            if (elapsedSec < durSec) {
                effectiveInterpDurationTicks = durationTicks;
                effectiveInterpDelaySeconds = (float) -elapsedSec;
            } else {
                effectiveInterpDurationTicks = 0;
                effectiveInterpDelaySeconds = 0.0f;
            }
        } else {
            effectiveInterpDurationTicks = 0;
            effectiveInterpDelaySeconds = 0.0f;
        }
        interpolationSeq = (interpolationSeq % DisplayEntityProperties.MAX_INTERP_SEQ) + 1;
        startInterpolationTriggered = false;
        transformDirty = false;
        innerTransformDirty = false;
    }

    private void advanceInnerTransformTiming() {
        // Context/item changes fold into right_rot and scale, so bump interp_seq to latch immediately.
        int durationTicks = getTransformationInterpolationDuration();
        if (receivedInitialMetadata && durationTicks > 0 && interpolationStartNanos != Long.MIN_VALUE) {
            double durSec = durationTicks * (double) DisplayEntityProperties.SECONDS_PER_TICK;
            double elapsedSec = (System.nanoTime() - interpolationStartNanos) * 1e-9;
            if (elapsedSec < durSec) {
                effectiveInterpDurationTicks = durationTicks;
                effectiveInterpDelaySeconds = (float) -elapsedSec;
            } else {
                effectiveInterpDurationTicks = 0;
                effectiveInterpDelaySeconds = 0.0f;
            }
        } else {
            effectiveInterpDurationTicks = 0;
            effectiveInterpDelaySeconds = 0.0f;
        }
        interpolationSeq = (interpolationSeq % DisplayEntityProperties.MAX_INTERP_SEQ) + 1;
        innerTransformDirty = false;
    }

    private void syncCustomDisplayProperties() {
        if (!usesCustomDisplayEntity()) {
            return;
        }
        DisplayEntityProperties.applyProperties(
                propertyManager,
                getBillboard(),
                displayYaw,
                displayPitch,
                getBaseTranslation(),
                getLeftRotation(),
                getBaseScale(),
                getRightRotation(),
                currentInnerTransform(),
                currentItemPose(),
                effectiveInterpDurationTicks,
                effectiveInterpDelaySeconds,
                interpolationSeq,
                getPosRotInterpolationDuration()
        );
        updateShadowMetadata();
    }

    private boolean hasActiveShadowConfig() {
        return !javaInvisible
                && Float.isFinite(getShadowRadius()) && getShadowRadius() > 0.0f
                && Float.isFinite(getShadowStrength()) && getShadowStrength() > 0.0f;
    }

    private boolean updateShadowMetadata() {
        if (!usesCustomDisplayEntity()) {
            return false;
        }

        int newVariant = 0;
        int newMarkVariant = 0;
        if (hasActiveShadowConfig()) {
            DisplayShadow.Placement placement = DisplayShadow.resolvePlacement(
                    session, position, getShadowRadius(), getShadowStrength()
            );
            if (placement != null) {
                newVariant = DisplayShadow.packVariant(placement.radius(), placement.alpha());
                if (newVariant > 0) {
                    newMarkVariant = DisplayShadow.packOffsetMarkVariant(placement.offsetY());
                }
            }
        }

        boolean invisible = newVariant == 0;
        boolean changed = newVariant != lastShadowVariant
                || newMarkVariant != lastShadowMarkVariant
                || getFlag(EntityFlag.INVISIBLE) != invisible;
        if (changed) {
            lastShadowVariant = newVariant;
            lastShadowMarkVariant = newMarkVariant;
            metadata.put(EntityDataTypes.VARIANT, newVariant);
            metadata.put(EntityDataTypes.MARK_VARIANT, newMarkVariant);
            setFlag(EntityFlag.INVISIBLE, invisible);
        }
        return changed;
    }

    private void syncViewRangeVisibility() {
        if (!spawnedOnce) {
            return;
        }
        boolean visible = isWithinViewRange();
        if (!visible && valid) {
            culledByViewRange = true;
            positionStepsLeft = 0;
            super.despawnEntity();
        } else if (visible && culledByViewRange && !valid) {
            culledByViewRange = false;
            spawnToBedrock();
        }
    }

    private boolean isWithinViewRange() {
        float viewRange = getViewDistance();
        if (!Float.isFinite(viewRange) || viewRange <= 0.0f) {
            return false;
        }
        SessionPlayerEntity player = session.getPlayerEntity();
        if (player == null) {
            return true;
        }
        Vector3f playerPosition = player.bedrockPosition();
        if (playerPosition == null) {
            return true;
        }
        Vector3f displayPosition = this.position.add(getBaseTranslation());
        double maxDistance = viewRange * DEFAULT_VIEW_RANGE_DISTANCE;
        return displayPosition.distanceSquared(playerPosition) <= maxDistance * maxDistance;
    }
}
