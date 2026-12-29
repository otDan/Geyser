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

import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.protocol.bedrock.data.definitions.ItemDefinition;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.geysermc.geyser.api.block.custom.CustomBlockData;
import org.geysermc.geyser.api.block.custom.CustomBlockState;
import org.geysermc.geyser.entity.BedrockEntityDefinitions;
import org.geysermc.geyser.entity.display.DisplayEntityProperties;
import org.geysermc.geyser.entity.display.DisplayItemPose;
import org.geysermc.geyser.entity.display.DisplayTransform;
import org.geysermc.geyser.entity.spawn.EntitySpawnContext;
import org.geysermc.geyser.item.Items;
import org.geysermc.geyser.item.type.Item;
import org.geysermc.geyser.level.block.Blocks;
import org.geysermc.geyser.level.block.type.BlockState;
import org.geysermc.geyser.registry.BlockRegistries;
import org.geysermc.geyser.registry.type.BlockMappings;
import org.geysermc.geyser.registry.type.GeyserBedrockBlock;
import org.geysermc.geyser.registry.type.ItemMapping;
import org.geysermc.geyser.registry.type.ItemMappings;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.type.IntEntityMetadata;

/**
 * Translates Java {@code minecraft:block_display} entities to {@code geyser:display}
 * (falling back to {@code minecraft:falling_block} when the integrated pack is unavailable).
 */
public class BlockDisplayEntity extends EquipmentDisplayEntity {
    private int javaBlockStateId = 0;

    public BlockDisplayEntity(EntitySpawnContext context) {
        super(DisplayEntityProperties.resolveContext(context, BedrockEntityDefinitions.FALLING_BLOCK));
    }

    @Override
    protected void initializeMetadata() {
        super.initializeMetadata();
        if (!usesCustomDisplayEntity()) {
            setFlag(EntityFlag.HAS_GRAVITY, false);
            setFlag(EntityFlag.HAS_COLLISION, false);
            setFlag(EntityFlag.NO_AI, true);
            applyFallbackBlockMetadata();
        }
    }

    @Override
    protected DisplayTransform.PostTransform currentInnerTransform() {
        return DisplayTransform.PostTransform.BLOCK_DISPLAY;
    }

    @Override
    protected DisplayItemPose currentItemPose() {
        return DisplayItemPose.BLOCK;
    }

    public void setDisplayedBlock(IntEntityMetadata blockStateMeta) {
        setDisplayedBlockState(blockStateMeta.getPrimitiveValue());
    }

    public void setDisplayedBlockState(int javaBlockStateId) {
        this.javaBlockStateId = javaBlockStateId;

        BlockMappings blockMappings = session.getBlockMappings();
        if (blockMappings == null) {
            this.displayedItem = ItemData.AIR;
            updateMainHand();
            return;
        }

        GeyserBedrockBlock bedrockBlock = blockMappings.getBedrockBlock(javaBlockStateId);
        if (!usesCustomDisplayEntity()) {
            metadata.put(EntityDataTypes.BLOCK, bedrockBlock != null ? bedrockBlock : blockMappings.getBedrockAir());
            if (valid) {
                updateBedrockMetadata();
            }
            return;
        }

        BlockState blockState = BlockRegistries.BLOCK_STATES.get(javaBlockStateId);
        if (bedrockBlock == null || bedrockBlock == blockMappings.getBedrockAir()
                || (blockState != null && isAirBlock(blockState))) {
            this.displayedItem = ItemData.AIR;
        } else {
            ItemDefinition itemDefinition = resolveBlockItemDefinition(javaBlockStateId, blockState, bedrockBlock);
            this.displayedItem = itemDefinition != null && !ItemDefinition.AIR.equals(itemDefinition)
                    ? ItemData.builder().definition(itemDefinition).blockDefinition(bedrockBlock).count(1).build()
                    : ItemData.AIR;
        }

        markDisplayPropertiesDirty();
        updateMainHand();
    }

    public int displayedBlockStateId() {
        return javaBlockStateId;
    }

    private void applyFallbackBlockMetadata() {
        BlockMappings blockMappings = session.getBlockMappings();
        if (blockMappings != null) {
            GeyserBedrockBlock bedrockBlock = blockMappings.getBedrockBlock(javaBlockStateId);
            metadata.put(EntityDataTypes.BLOCK, bedrockBlock != null ? bedrockBlock : blockMappings.getBedrockAir());
        }
    }

    private static boolean isAirBlock(BlockState blockState) {
        return blockState.is(Blocks.AIR) || blockState.is(Blocks.CAVE_AIR) || blockState.is(Blocks.VOID_AIR);
    }

    private @Nullable ItemDefinition resolveBlockItemDefinition(
            int javaBlockStateId,
            @Nullable BlockState blockState,
            GeyserBedrockBlock bedrockBlock
    ) {
        ItemMappings itemMappings = session.getItemMappings();
        if (itemMappings == null) {
            return null;
        }

        CustomBlockState customBlockState = BlockRegistries.CUSTOM_BLOCK_STATE_OVERRIDES.get(javaBlockStateId);
        if (customBlockState != null && itemMappings.getCustomBlockItemDefinitions() != null) {
            ItemDefinition customDef = itemMappings.getCustomBlockItemDefinitions().get(customBlockState.block());
            if (customDef != null && !ItemDefinition.AIR.equals(customDef)) {
                return customDef;
            }
        }

        if (blockState != null) {
            CustomBlockData customOverride = BlockRegistries.CUSTOM_BLOCK_ITEM_OVERRIDES.get(
                    blockState.block().javaIdentifier().asString()
            );
            if (customOverride != null && itemMappings.getCustomBlockItemDefinitions() != null) {
                ItemDefinition customDef = itemMappings.getCustomBlockItemDefinitions().get(customOverride);
                if (customDef != null && !ItemDefinition.AIR.equals(customDef)) {
                    return customDef;
                }
            }

            Item javaItem = blockState.block().asItem();
            if (javaItem != null && javaItem != Items.AIR) {
                ItemMapping mapping = itemMappings.getMapping(javaItem);
                if (mapping != null && mapping != ItemMapping.AIR && mapping.getBedrockDefinition() != null
                        && !ItemDefinition.AIR.equals(mapping.getBedrockDefinition())) {
                    return mapping.getBedrockDefinition();
                }
            }

            ItemMapping byIdentifier = itemMappings.getMapping(blockState.block().javaIdentifier().asString());
            if (byIdentifier != null && byIdentifier != ItemMapping.AIR && byIdentifier.getBedrockDefinition() != null
                    && !ItemDefinition.AIR.equals(byIdentifier.getBedrockDefinition())) {
                return byIdentifier.getBedrockDefinition();
            }
        }

        String bedrockName = bedrockBlock.getState() != null ? bedrockBlock.getState().getString("name") : null;
        if (bedrockName != null && !bedrockName.isEmpty()) {
            return itemMappings.getDefinition(bedrockName);
        }
        return null;
    }
}
