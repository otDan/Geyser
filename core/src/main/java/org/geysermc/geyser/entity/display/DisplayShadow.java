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
import org.cloudburstmc.math.vector.Vector3f;
import org.geysermc.geyser.api.block.custom.CustomBlockState;
import org.geysermc.geyser.api.block.custom.component.BoxComponent;
import org.geysermc.geyser.level.WorldManager;
import org.geysermc.geyser.level.block.Blocks;
import org.geysermc.geyser.level.block.type.Block;
import org.geysermc.geyser.level.block.type.BlockState;
import org.geysermc.geyser.level.physics.BoundingBox;
import org.geysermc.geyser.registry.BlockRegistries;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.geyser.session.cache.ChunkCache;
import org.geysermc.geyser.translator.collision.BlockCollision;
import org.geysermc.geyser.util.BlockUtils;

/**
 * Resolves ground-shadow placement and encodes shadow geometry parameters into Bedrock's
 * {@code VARIANT} and {@code MARK_VARIANT} entity data fields for {@code geyser:display}.
 */
public final class DisplayShadow {
    public static final float MAX_RADIUS = 32.0f;
    public static final float SURFACE_EPSILON = 0.015625f;

    public record Placement(float radius, float alpha, float offsetY) {
    }

    private DisplayShadow() {
    }

    /**
     * Finds the highest supporting surface beneath {@code position} within shadow reach and clips
     * the shadow radius along cardinal axes so it does not overhang narrow pedestals.
     */
    public static @Nullable Placement resolvePlacement(
            GeyserSession session,
            Vector3f position,
            float shadowRadius,
            float shadowStrength
    ) {
        float effectiveRadius = Float.isFinite(shadowRadius)
                ? Math.min(Math.max(0.0f, shadowRadius), MAX_RADIUS)
                : 0.0f;
        float strength = Float.isFinite(shadowStrength) ? Math.max(0.0f, shadowStrength) : 0.0f;
        if (effectiveRadius <= 0.0f || strength <= 0.0f) {
            return null;
        }

        WorldManager worldManager = session.getGeyser() != null ? session.getGeyser().getWorldManager() : null;
        ChunkCache chunkCache = session.getChunkCache();
        boolean useWorldManager = worldManager != null && worldManager.hasOwnChunkCache();
        boolean useChunkCache = !useWorldManager && chunkCache != null && chunkCache.isCache();
        if (!useWorldManager && !useChunkCache) {
            return new Placement(effectiveRadius, Math.min(1.0f, strength * 0.5f), SURFACE_EPSILON);
        }

        int bx = (int) Math.floor(position.getX());
        int bz = (int) Math.floor(position.getZ());
        int startY = (int) Math.floor(position.getY());
        float maxReach = Math.min(effectiveRadius, strength / 0.5f);
        int minBlockY = (int) Math.floor(position.getY() - maxReach) - 1;

        for (int by = startY; by >= minBlockY; by--) {
            int blockId = blockAt(session, useWorldManager, worldManager, chunkCache, bx, by, bz);
            float topRelative = supportingSurfaceTop(blockId);
            if (Float.isNaN(topRelative)) {
                continue;
            }
            float surfaceY = by + topRelative;
            if (surfaceY > position.getY() + 0.01f) {
                continue;
            }
            float heightAboveGround = Math.max(0.0f, position.getY() - surfaceY);
            if (heightAboveGround > effectiveRadius) {
                return null;
            }
            float alpha = (strength - heightAboveGround * 0.5f) * 0.5f;
            if (alpha <= 0.0f) {
                return null;
            }
            float clippedRadius = clipRadiusToSupport(
                    session, useWorldManager, worldManager, chunkCache, position, bx, by, bz, surfaceY, effectiveRadius
            );
            if (clippedRadius <= 0.0f) {
                return null;
            }
            float offsetY = (surfaceY + SURFACE_EPSILON) - position.getY();
            return new Placement(clippedRadius, Math.min(1.0f, alpha), offsetY);
        }
        return null;
    }

    /**
     * Packs display ground-shadow radius (blocks, clamped to {@code [0, 32]}) and effective opacity
     * ({@code [0, 1]}) into a 22-bit integer carried by {@code EntityDataTypes.VARIANT} ({@code q.variant}).
     * Returns {@code 0} when no visible shadow should be rendered.
     */
    public static int packVariant(float radiusBlocks, float effectiveAlpha) {
        if (!Float.isFinite(radiusBlocks) || !Float.isFinite(effectiveAlpha)
                || radiusBlocks <= 0.0f || effectiveAlpha <= 0.0f) {
            return 0;
        }
        float clampedRadius = Math.min(radiusBlocks, MAX_RADIUS);
        float clampedAlpha = Math.min(effectiveAlpha, 1.0f);
        int radiusQ = Math.min(8192, Math.round(clampedRadius * 256.0f));
        int alphaQ = Math.min(255, Math.round(clampedAlpha * 255.0f));
        if (radiusQ <= 0 || alphaQ <= 0) {
            return 0;
        }
        return (radiusQ << 8) | alphaQ;
    }

    /**
     * Packs the vertical offset from the display entity's origin down to the supporting ground
     * surface (clamped to {@code [-32, +1]} blocks) for {@code EntityDataTypes.MARK_VARIANT}.
     */
    public static int packOffsetMarkVariant(float offsetBlocks) {
        if (!Float.isFinite(offsetBlocks)) {
            return 32 * 512;
        }
        float clamped = Math.max(-MAX_RADIUS, Math.min(1.0f, offsetBlocks));
        return Math.max(0, Math.min(16896, Math.round((clamped + MAX_RADIUS) * 512.0f)));
    }

    private static float clipRadiusToSupport(
            GeyserSession session,
            boolean useWorldManager,
            WorldManager worldManager,
            ChunkCache chunkCache,
            Vector3f position,
            int bx,
            int by,
            int bz,
            float surfaceY,
            float effectiveRadius
    ) {
        float reachNegX = position.getX() - bx;
        float reachPosX = (bx + 1) - position.getX();
        float reachNegZ = position.getZ() - bz;
        float reachPosZ = (bz + 1) - position.getZ();

        boolean activeNegX = reachNegX < effectiveRadius;
        boolean activePosX = reachPosX < effectiveRadius;
        boolean activeNegZ = reachNegZ < effectiveRadius;
        boolean activePosZ = reachPosZ < effectiveRadius;

        int maxSteps = (int) Math.ceil(effectiveRadius);
        for (int step = 1; step <= maxSteps && (activeNegX || activePosX || activeNegZ || activePosZ); step++) {
            if (activeNegX) {
                if (hasSupportingSurfaceAt(session, useWorldManager, worldManager, chunkCache, bx - step, by, bz, surfaceY)) {
                    reachNegX += 1.0f;
                    activeNegX = reachNegX < effectiveRadius;
                } else {
                    activeNegX = false;
                }
            }
            if (activePosX) {
                if (hasSupportingSurfaceAt(session, useWorldManager, worldManager, chunkCache, bx + step, by, bz, surfaceY)) {
                    reachPosX += 1.0f;
                    activePosX = reachPosX < effectiveRadius;
                } else {
                    activePosX = false;
                }
            }
            if (activeNegZ) {
                if (hasSupportingSurfaceAt(session, useWorldManager, worldManager, chunkCache, bx, by, bz - step, surfaceY)) {
                    reachNegZ += 1.0f;
                    activeNegZ = reachNegZ < effectiveRadius;
                } else {
                    activeNegZ = false;
                }
            }
            if (activePosZ) {
                if (hasSupportingSurfaceAt(session, useWorldManager, worldManager, chunkCache, bx, by, bz + step, surfaceY)) {
                    reachPosZ += 1.0f;
                    activePosZ = reachPosZ < effectiveRadius;
                } else {
                    activePosZ = false;
                }
            }
        }

        float maxSupported = Math.min(Math.min(reachNegX, reachPosX), Math.min(reachNegZ, reachPosZ));
        return maxSupported < effectiveRadius ? Math.max(0.0f, maxSupported - 0.005f) : effectiveRadius;
    }

    private static boolean hasSupportingSurfaceAt(
            GeyserSession session,
            boolean useWorldManager,
            WorldManager worldManager,
            ChunkCache chunkCache,
            int x,
            int y,
            int z,
            float surfaceY
    ) {
        int blockId = blockAt(session, useWorldManager, worldManager, chunkCache, x, y, z);
        float topRelative = supportingSurfaceTop(blockId);
        if (Float.isNaN(topRelative) || Math.abs((y + topRelative) - surfaceY) > 0.05f) {
            return false;
        }
        int aboveId = blockAt(session, useWorldManager, worldManager, chunkCache, x, y + 1, z);
        float aboveTop = supportingSurfaceTop(aboveId);
        return Float.isNaN(aboveTop) || aboveTop < 0.99f;
    }

    private static int blockAt(
            GeyserSession session,
            boolean useWorldManager,
            WorldManager worldManager,
            ChunkCache chunkCache,
            int x,
            int y,
            int z
    ) {
        return useWorldManager
                ? worldManager.getBlockAt(session, x, y, z)
                : chunkCache.getBlockAt(x, y, z);
    }

    private static float supportingSurfaceTop(int blockId) {
        if (blockId == Block.JAVA_AIR_ID) {
            return Float.NaN;
        }
        var blockStates = BlockRegistries.BLOCK_STATES.get();
        if (blockStates != null && blockId >= 0 && blockId < blockStates.size()) {
            BlockState state = blockStates.get(blockId);
            if (state != null && (state.block() == Blocks.AIR
                    || state.block() == Blocks.CAVE_AIR
                    || state.block() == Blocks.VOID_AIR
                    || state.block() == Blocks.WATER
                    || state.block() == Blocks.LAVA)) {
                return Float.NaN;
            }
        }
        BlockCollision collision = BlockUtils.getCollision(blockId);
        if (collision != null && collision.getBoundingBoxes() != null && collision.getBoundingBoxes().length > 0) {
            double maxTop = 0.0;
            for (BoundingBox box : collision.getBoundingBoxes()) {
                double top = box.getMiddleY() + box.getSizeY() * 0.5;
                if (top > maxTop) {
                    maxTop = top;
                }
            }
            return maxTop > 0.0 ? (float) maxTop : Float.NaN;
        }
        CustomBlockState customState = BlockRegistries.CUSTOM_BLOCK_STATE_OVERRIDES.get(blockId);
        if (customState != null) {
            var boxes = customState.block().components().collisionBoxes();
            if (boxes != null && !boxes.isEmpty()) {
                float maxTopPx = 0.0f;
                for (BoxComponent box : boxes) {
                    float topPx = box.originY() + box.sizeY();
                    if (topPx > maxTopPx) {
                        maxTopPx = topPx;
                    }
                }
                return maxTopPx > 0.0f ? maxTopPx / 16.0f : Float.NaN;
            }
        }
        return Float.NaN;
    }
}
