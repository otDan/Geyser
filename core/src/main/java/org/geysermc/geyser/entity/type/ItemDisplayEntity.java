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
import org.checkerframework.checker.nullness.qual.Nullable;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.geysermc.geyser.entity.BedrockEntityDefinitions;
import org.geysermc.geyser.entity.display.DisplayContext;
import org.geysermc.geyser.entity.display.DisplayEntityProperties;
import org.geysermc.geyser.entity.display.DisplayItemPose;
import org.geysermc.geyser.entity.display.DisplayTransform;
import org.geysermc.geyser.entity.spawn.EntitySpawnContext;
import org.geysermc.geyser.impl.entity.HitboxImpl;
import org.geysermc.geyser.registry.type.ItemMapping;
import org.geysermc.geyser.translator.item.ItemTranslator;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.EntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.type.ByteEntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.item.ItemStack;

/**
 * Translates Java {@code minecraft:item_display} entities to {@code geyser:display}
 * (falling back to an invisible armor stand when the integrated pack is unavailable).
 */
@Getter
public class ItemDisplayEntity extends EquipmentDisplayEntity {
    private DisplayContext displayContext = DisplayContext.NONE;
    private DisplayItemPose itemPose = DisplayItemPose.FLAT_ITEM;
    private DisplayItemPose.SpecialItem specialItem = DisplayItemPose.SpecialItem.NONE;

    public ItemDisplayEntity(EntitySpawnContext context) {
        super(DisplayEntityProperties.resolveContext(context, BedrockEntityDefinitions.ARMOR_STAND));
    }

    @Override
    protected void initializeMetadata() {
        super.initializeMetadata();
        if (!usesCustomDisplayEntity()) {
            metadata.put(EntityDataTypes.HITBOX, HitboxImpl.DISABLED);
            setFlag(EntityFlag.INVISIBLE, true);
            setFlag(EntityFlag.HAS_COLLISION, false);
            setFlag(EntityFlag.HAS_GRAVITY, false);
            setFlag(EntityFlag.CAN_SHOW_NAME, false);
            setFlag(EntityFlag.HIDDEN_WHEN_INVISIBLE, false);
        }
    }

    @Override
    protected DisplayTransform.PostTransform currentInnerTransform() {
        return DisplayTransform.forItem(displayContext, itemPose, specialItem);
    }

    @Override
    protected DisplayItemPose currentItemPose() {
        return itemPose;
    }

    public void setItem(EntityMetadata<ItemStack, ?> entityMetadata) {
        setDisplayedItem(entityMetadata.getValue());
    }

    public void setDisplayedItem(@Nullable ItemStack stack) {
        if (stack == null || stack.getAmount() <= 0) {
            this.displayedItem = ItemData.AIR;
            this.itemPose = DisplayItemPose.FLAT_ITEM;
            this.specialItem = DisplayItemPose.SpecialItem.NONE;
        } else {
            this.displayedItem = ItemTranslator.translateToBedrock(session, stack);
            ItemMapping mapping = session.getItemMappings() != null
                    ? session.getItemMappings().getMapping(stack)
                    : null;
            this.itemPose = DisplayItemPose.classify(session, stack, mapping, this.displayedItem);
            this.specialItem = DisplayItemPose.classifySpecialItem(mapping);
        }
        markInnerTransformDirty();
        updateMainHand();
    }

    public void setDisplayType(ByteEntityMetadata entityMetadata) {
        DisplayContext newContext = DisplayContext.fromId(entityMetadata.getPrimitiveValue());
        if (this.displayContext == newContext) {
            return;
        }
        this.displayContext = newContext;
        markInnerTransformDirty();
    }
}
