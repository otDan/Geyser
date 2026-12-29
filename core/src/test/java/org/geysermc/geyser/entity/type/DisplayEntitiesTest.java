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

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.cloudburstmc.math.imaginary.Quaternionf;
import org.cloudburstmc.math.vector.Vector2f;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.cloudburstmc.protocol.bedrock.data.definitions.ItemDefinition;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.cloudburstmc.protocol.bedrock.data.entity.FloatEntityProperty;
import org.cloudburstmc.protocol.bedrock.data.entity.IntEntityProperty;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.cloudburstmc.protocol.bedrock.packet.AddEntityPacket;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.MobEquipmentPacket;
import org.cloudburstmc.protocol.bedrock.packet.MoveEntityAbsolutePacket;
import org.cloudburstmc.protocol.bedrock.packet.MoveEntityDeltaPacket;
import org.cloudburstmc.protocol.bedrock.packet.RemoveEntityPacket;
import org.cloudburstmc.protocol.bedrock.packet.SetEntityDataPacket;
import org.geysermc.geyser.GeyserImpl;
import org.geysermc.geyser.api.block.custom.CustomBlockData;
import org.geysermc.geyser.api.block.custom.CustomBlockState;
import org.geysermc.geyser.api.entity.custom.CustomEntityDefinition;
import org.geysermc.geyser.api.entity.definition.GeyserEntityDefinition;
import org.geysermc.geyser.api.entity.property.GeyserEntityProperty;
import org.geysermc.geyser.api.entity.property.type.GeyserBooleanEntityProperty;
import org.geysermc.geyser.api.entity.property.type.GeyserEnumEntityProperty;
import org.geysermc.geyser.api.entity.property.type.GeyserFloatEntityProperty;
import org.geysermc.geyser.api.entity.property.type.GeyserIntEntityProperty;
import org.geysermc.geyser.api.entity.property.type.GeyserStringEnumProperty;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineEntitiesEvent;
import org.geysermc.geyser.api.event.lifecycle.GeyserDefineEntityPropertiesEvent;
import org.geysermc.geyser.api.util.Identifier;
import org.geysermc.geyser.configuration.GeyserConfig;
import org.geysermc.geyser.entity.BedrockEntityDefinition;
import org.geysermc.geyser.entity.CustomBedrockEntityDefinition;
import org.geysermc.geyser.entity.VanillaEntities;
import org.geysermc.geyser.entity.display.DisplayEntityProperties;
import org.geysermc.geyser.entity.display.DisplayItemPose;
import org.geysermc.geyser.entity.display.DisplayTransform;
import org.geysermc.geyser.entity.properties.GeyserEntityProperties;
import org.geysermc.geyser.entity.properties.GeyserEntityPropertyManager;
import org.geysermc.geyser.entity.properties.type.FloatProperty;
import org.geysermc.geyser.entity.properties.type.IntProperty;
import org.geysermc.geyser.entity.spawn.EntitySpawnContext;
import org.geysermc.geyser.entity.type.DisplayBaseEntity.Billboard;
import org.geysermc.geyser.impl.entity.HitboxImpl;
import org.geysermc.geyser.item.Items;
import org.geysermc.geyser.level.WorldManager;
import org.geysermc.geyser.level.block.type.Block;
import org.geysermc.geyser.registry.BlockRegistries;
import org.geysermc.geyser.registry.Registries;
import org.geysermc.geyser.registry.type.BlockMappings;
import org.geysermc.geyser.registry.type.GeyserBedrockBlock;
import org.geysermc.geyser.registry.type.ItemMapping;
import org.geysermc.geyser.registry.type.ItemMappings;
import org.geysermc.geyser.scoreboard.network.util.GeyserMockContext;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.geyser.translator.collision.SolidCollision;
import org.geysermc.geyser.translator.item.ItemTranslator;
import org.geysermc.geyser.util.BlockUtils;
import org.geysermc.geyser.util.EntityUtils;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.MetadataTypes;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.type.ByteEntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.type.FloatEntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.type.IntEntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.type.ObjectEntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.type.EntityType;
import org.geysermc.mcprotocollib.protocol.data.game.item.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

public class DisplayEntitiesTest {

    @AfterEach
    void cleanup() {
        Registries.BEDROCK_ENTITY_DEFINITIONS.get().remove(DisplayEntityProperties.DISPLAY_ENTITY_ID);
        BlockRegistries.CUSTOM_BLOCK_STATE_OVERRIDES.get().clear();
    }

    @Test
    void registrationHonorsIntegratedPackConfigAndClampsProperties() {
        GeyserMockContext.mockContext(context -> {
            GeyserConfig.GameplayConfig gameplayConfig = mock(GeyserConfig.GameplayConfig.class);
            when(context.mockOrSpy(GeyserConfig.class).gameplay()).thenReturn(gameplayConfig);

            when(gameplayConfig.enableIntegratedPack()).thenReturn(false);
            DisplayEntityProperties.registerEntity(entitiesEvent());
            assertNull(Registries.BEDROCK_ENTITY_DEFINITIONS.get(DisplayEntityProperties.DISPLAY_ENTITY_ID));

            when(gameplayConfig.enableIntegratedPack()).thenReturn(true);
            CustomBedrockEntityDefinition def = registerCustomDisplayEntity();
            assertEquals(20, def.registeredProperties().getProperties().size());

            GeyserEntityPropertyManager mgr = new GeyserEntityPropertyManager(def.registeredProperties());
            DisplayEntityProperties.applyProperties(
                    mgr, Billboard.CENTER, 725.0f, Float.NaN,
                    Vector3f.from(5000.0f, -5000.0f, 1.5f),
                    Quaternionf.fromAngleDegAxis(90.0f, 0.0f, 1.0f, 0.0f).mul(-3.0f),
                    Vector3f.from(2500.0f, -2500.0f, 2.0f),
                    Quaternionf.from(Float.NaN, 0.0f, 0.0f, 1.0f),
                    DisplayTransform.PostTransform.IDENTITY,
                    DisplayItemPose.SPEAR,
                    99_999, -999.0f, 2_000_000, 99_999
            );

            List<IntEntityProperty> ints = new ArrayList<>();
            List<FloatEntityProperty> floats = new ArrayList<>();
            mgr.applyIntProperties(ints);
            mgr.applyFloatProperties(floats);

            int flags = intProp(def, ints, "flags");
            assertEquals(Billboard.CENTER.ordinal(), flags & 0x3);
            assertEquals(DisplayItemPose.SPEAR.id(), (flags >> 2) & 0xF);
            assertEquals(DisplayEntityProperties.MAX_INTERP_SEQ, flags >> 6);
            assertTrue(DisplayEntityProperties.MAX_FLAGS <= 1_000_000);

            int durations = intProp(def, ints, "durations");
            assertEquals(DisplayEntityProperties.MAX_INTERP_DURATION_TICKS, durations & 0xFFF);
            assertEquals(DisplayEntityProperties.MAX_POS_ROT_DURATION_TICKS, (durations >> 12) & 0x7F);
            assertTrue(DisplayEntityProperties.MAX_DURATIONS <= 1_000_000);

            // GeyserEntityProperties enforces Bedrock's 32-property cap strictly (33rd throws).
            GeyserEntityProperties capped = new GeyserEntityProperties();
            for (int i = 0; i < 32; i++) {
                capped.add("test:cap", new IntProperty(Identifier.of("test", "p" + i), 10, 0, 0));
            }
            assertThrows(IllegalArgumentException.class,
                    () -> capped.add("test:cap", new IntProperty(Identifier.of("test", "p32"), 10, 0, 0)));

            assertEquals(1000.0f, floatProp(def, floats, "tx"), 1e-4f);
            assertEquals(-1000.0f, floatProp(def, floats, "ty"), 1e-4f);
            assertEquals(5.0f, floatProp(def, floats, "yaw"), 1e-4f);
            assertEquals(0.0f, floatProp(def, floats, "pitch"), 1e-4f);
            assertEquals(0.0f, floatProp(def, floats, "rqx"), 1e-4f);
            assertEquals(0.0f, floatProp(def, floats, "rqy"), 1e-4f);
            assertEquals(0.0f, floatProp(def, floats, "rqz"), 1e-4f);
            assertEquals(-DisplayEntityProperties.MAX_INTERP_DELAY_SECONDS, floatProp(def, floats, "interp_delay"), 1e-4f);
        });
    }

    @Test
    void itemDisplaySupportsBatchingInterpolationShadowsCullingAndFallback() {
        GeyserMockContext.mockSession(context -> {
            enableIntegratedPack(context, true);
            CustomBedrockEntityDefinition customDef = registerCustomDisplayEntity();

            GeyserSession session = context.session();
            AtomicReference<Vector3f> playerPos = new AtomicReference<>(Vector3f.from(0.0f, 64.0f, 0.0f));
            when(session.getPlayerEntity().position()).thenAnswer(inv -> playerPos.get());
            when(session.getPlayerEntity().bedrockPosition()).thenAnswer(inv -> playerPos.get());

            ItemMapping swordMap = mock(ItemMapping.class);
            when(swordMap.getJavaItem()).thenReturn(Items.DIAMOND_SWORD);
            when(swordMap.isBlock()).thenReturn(false);

            ItemMappings itemMappings = mock(ItemMappings.class);
            when(itemMappings.getMapping(any(ItemStack.class))).thenReturn(swordMap);
            when(session.getItemMappings()).thenReturn(itemMappings);
            ItemData bedrockSword = ItemData.builder().definition(mock(ItemDefinition.class)).count(1).build();

            WorldManager worldManager = mock(WorldManager.class);
            when(worldManager.hasOwnChunkCache()).thenReturn(true);
            for (int x = 1; x <= 3; x++) {
                for (int z = 3; z <= 5; z++) {
                    when(worldManager.getBlockAt(session, x, 64, z)).thenReturn(1);
                    when(worldManager.getBlockAt(session, x, 65, z)).thenReturn(Block.JAVA_AIR_ID);
                }
            }
            when(worldManager.getBlockAt(session, 20, 64, 4)).thenReturn(1);
            when(context.mockOrSpy(GeyserImpl.class).getWorldManager()).thenReturn(worldManager);

            try (var translator = mockStatic(ItemTranslator.class);
                 var blockUtils = mockStatic(BlockUtils.class)) {
                translator.when(() -> ItemTranslator.translateToBedrock(any(GeyserSession.class), any(ItemStack.class)))
                        .thenReturn(bedrockSword);
                blockUtils.when(() -> BlockUtils.getCollision(1)).thenReturn(new SolidCollision(null));

                ItemDisplayEntity item = new ItemDisplayEntity(new EntitySpawnContext(
                        session, VanillaEntities.ITEM_DISPLAY, 42, UUID.randomUUID(),
                        VanillaEntities.ITEM_DISPLAY.defaultBedrockDefinition(),
                        Vector3f.from(2.5f, 65.55f, 4.5f), Vector3f.ZERO, -45.0f, 30.0f, -45.0f, null
                ));
                item.spawnEntity();

                List<BedrockPacket> spawnPackets = drainPackets(context);
                AddEntityPacket add = lastOf(spawnPackets, AddEntityPacket.class);
                assertEquals("geyser:display", add.getIdentifier());
                assertEquals(Vector2f.ZERO, add.getRotation());
                assertEquals(-45.0f, floatProp(customDef, add.getProperties().getFloatProperties(), "yaw"), 1e-3f);
                assertNull(add.getMetadata().get(EntityDataTypes.COLOR));
                NbtMap hitbox = add.getMetadata().get(EntityDataTypes.HITBOX);
                assertEquals(-5_000.0f, hitbox.getList("Hitboxes", NbtType.COMPOUND).getFirst().getFloat("PivotY"));
                assertEquals(List.of(), HitboxImpl.fromMetaData(hitbox));

                // First post-spawn metadata batch initializes render state directly (interp_dur == 0).
                item.setTranslation(new ObjectEntityMetadata<>(11, MetadataTypes.VECTOR3, Vector3f.from(0.25f, 0.5f, -0.75f)));
                item.setTransformationInterpolationDuration(new IntEntityMetadata(9, MetadataTypes.INT, 20));
                item.setInterpolationDelay(new IntEntityMetadata(8, MetadataTypes.INT, 0));
                item.setDisplayedItem(new ItemStack(1, 1, null));
                item.updateBedrockMetadata();

                List<BedrockPacket> firstBatch = drainPackets(context);
                assertEquals(1, firstBatch.stream().filter(SetEntityDataPacket.class::isInstance).count());
                int firstDurs = intProp(customDef, lastOf(firstBatch, SetEntityDataPacket.class).getProperties().getIntProperties(), "durations");
                assertEquals(0, firstDurs & 0xFFF);
                assertEquals(bedrockSword, lastOf(firstBatch, MobEquipmentPacket.class).getItem());

                // Second batch triggers client-side interpolation with delay and increments interp_seq.
                item.setTranslation(new ObjectEntityMetadata<>(11, MetadataTypes.VECTOR3, Vector3f.from(1.0f, 0.5f, 0.0f)));
                item.setInterpolationDelay(new IntEntityMetadata(8, MetadataTypes.INT, 4));
                item.setPosRotInterpolationDuration(new IntEntityMetadata(10, MetadataTypes.INT, 5));
                item.updateBedrockMetadata();

                var animProps = lastOf(drainPackets(context), SetEntityDataPacket.class).getProperties();
                int animDurs = intProp(customDef, animProps.getIntProperties(), "durations");
                int animFlags = intProp(customDef, animProps.getIntProperties(), "flags");
                assertEquals(20, animDurs & 0xFFF);
                assertEquals(5, (animDurs >> 12) & 0x7F);
                assertEquals(0.2f, floatProp(customDef, animProps.getFloatProperties(), "interp_delay"), 1e-5f);
                assertEquals(2, animFlags >> 6);

                // Updating interpolation duration alone does not bump interp_seq or restart a running interpolation.
                item.setTransformationInterpolationDuration(new IntEntityMetadata(9, MetadataTypes.INT, 40));
                item.updateBedrockMetadata();
                assertEquals(2, intProp(customDef, lastOf(drainPackets(context), SetEntityDataPacket.class)
                        .getProperties().getIntProperties(), "flags") >> 6);

                // Changing display context alone bumps interp_seq so the client latches folded context scale/rot.
                item.setDisplayType(new ByteEntityMetadata(24, MetadataTypes.BYTE, (byte) 7)); // GROUND (scale 0.5)
                item.updateBedrockMetadata();
                var ctxProps = lastOf(drainPackets(context), SetEntityDataPacket.class).getProperties();
                assertEquals(3, intProp(customDef, ctxProps.getIntProperties(), "flags") >> 6);
                assertEquals(0.5f, floatProp(customDef, ctxProps.getFloatProperties(), "sx"), 1e-4f);

                // Rotation updates keep displayYaw/displayPitch intact and skip redundant move packets on pure rotation.
                item.updateHeadLookRotation(0.0f);
                item.moveRelative(0.0, 0.0, 0.0, -30.0f, 15.0f, 0.0f, false);
                List<BedrockPacket> rotOnlyPackets = drainPackets(context);
                assertEquals(0, rotOnlyPackets.stream().filter(MoveEntityDeltaPacket.class::isInstance).count());
                assertEquals(0, rotOnlyPackets.stream().filter(MoveEntityAbsolutePacket.class::isInstance).count());
                assertEquals(-30.0f, item.getDisplayYaw(), 1e-4f);

                // Pure rotation via moveAbsoluteRaw also skips MoveEntityAbsolutePacket.
                item.moveAbsoluteRaw(Vector3f.from(2.5f, 65.55f, 4.5f), 90.0f, 10.0f, 90.0f, false, false);
                assertEquals(0, drainPackets(context).stream().filter(MoveEntityAbsolutePacket.class::isInstance).count());

                // Multi-tick teleport_duration steps position evenly over (duration - 2) ticks, while far teleports snap.
                item.setPosRotInterpolationDuration(new IntEntityMetadata(10, MetadataTypes.INT, 10));
                item.moveAbsoluteRaw(Vector3f.from(10.5f, 65.55f, 4.5f), 90.0f, 10.0f, 90.0f, false, false);
                for (int i = 0; i < 12; i++) {
                    item.tick();
                }
                List<Float> steppedX = drainPackets(context).stream()
                        .filter(MoveEntityAbsolutePacket.class::isInstance)
                        .map(MoveEntityAbsolutePacket.class::cast)
                        .peek(p -> assertFalse(p.isTeleported()))
                        .map(p -> p.getPosition().getX())
                        .toList();
                assertEquals(List.of(3.5f, 4.5f, 5.5f, 6.5f, 7.5f, 8.5f, 9.5f, 10.5f), steppedX);

                // Far teleport (>64 blocks -> teleported=true) snaps immediately in one teleported packet.
                item.moveAbsoluteRaw(Vector3f.from(2.5f, 65.55f, 4.5f), 90.0f, 10.0f, 90.0f, false, true);
                assertTrue(lastOf(drainPackets(context), MoveEntityAbsolutePacket.class).isTeleported());

                // Mounted displays sit at mount height and enable SEAT_HAS_ROTATION so mounts don't twist them.
                LivingEntity mount = mock(LivingEntity.class);
                when(mount.getEntityType()).thenReturn(EntityType.PIG);
                when(mount.getBoundingBoxHeight()).thenReturn(0.9f);
                EntityUtils.updateRiderRotationLock(item, mount, true);
                EntityUtils.updateMountOffset(item, mount, true, true, 0, 1);
                item.updateBedrockMetadata();
                var mountMeta = lastOf(drainPackets(context), SetEntityDataPacket.class).getMetadata();
                assertEquals(Vector3f.from(0.0f, 0.9f, 0.0f), mountMeta.get(EntityDataTypes.SEAT_OFFSET));
                assertEquals(true, mountMeta.get(EntityDataTypes.SEAT_HAS_ROTATION));

                // Ground shadow toggles INVISIBLE, respects Java invisible flag, and clips radius on 1x1 pedestal.
                item.setShadowRadius(new FloatEntityMetadata(18, MetadataTypes.FLOAT, 0.8f));
                item.setShadowStrength(new FloatEntityMetadata(19, MetadataTypes.FLOAT, 1.0f));
                item.updateBedrockMetadata();
                assertFalse(item.getFlag(EntityFlag.INVISIBLE));
                // Shadow-only metadata updates do not re-send entity properties.
                SetEntityDataPacket shadowPacket = lastOf(drainPackets(context), SetEntityDataPacket.class);
                assertTrue(shadowPacket.getProperties().getFloatProperties().isEmpty());

                item.setFlags(new ByteEntityMetadata(0, MetadataTypes.BYTE, (byte) 0x20));
                item.updateBedrockMetadata();
                assertTrue(item.getFlag(EntityFlag.INVISIBLE));
                drainPackets(context);

                item.setFlags(new ByteEntityMetadata(0, MetadataTypes.BYTE, (byte) 0));
                item.moveAbsoluteRaw(Vector3f.from(20.5f, 65.5f, 4.5f), 0.0f, 0.0f, 0.0f, false, true);
                float pedestalRadius = (lastOf(drainPackets(context), SetEntityDataPacket.class)
                        .getMetadata().get(EntityDataTypes.VARIANT) >> 8) / 256.0f;
                assertTrue(pedestalRadius > 0.48f && pedestalRadius < 0.5f);

                // View-range culling despawns when far and respawns when back in range.
                item.setViewDistance(new FloatEntityMetadata(17, MetadataTypes.FLOAT, 4.0f / 64.0f));
                playerPos.set(Vector3f.from(50.0f, 64.0f, 0.0f));
                item.tick();
                assertEquals(1, drainPackets(context).stream().filter(RemoveEntityPacket.class::isInstance).count());

                playerPos.set(Vector3f.from(20.5f, 65.5f, 4.5f));
                item.tick();
                assertEquals(1, drainPackets(context).stream().filter(AddEntityPacket.class::isInstance).count());

                // NaN view_range is culled immediately on spawn.
                ItemDisplayEntity nanView = new ItemDisplayEntity(new EntitySpawnContext(
                        session, VanillaEntities.ITEM_DISPLAY, 44, UUID.randomUUID(),
                        VanillaEntities.ITEM_DISPLAY.defaultBedrockDefinition(),
                        Vector3f.from(20.5f, 65.5f, 4.5f), Vector3f.ZERO, 0.0f, 0.0f, 0.0f, null
                ));
                nanView.setViewDistance(new FloatEntityMetadata(17, MetadataTypes.FLOAT, Float.NaN));
                nanView.spawnEntity();
                assertTrue(drainPackets(context).isEmpty());

                // Extension custom entity override in EntitySpawnContext is preserved.
                BedrockEntityDefinition extensionOverride = new CustomBedrockEntityDefinition(
                        Identifier.of("test", "custom_override"), new GeyserEntityProperties());
                ItemDisplayEntity overridden = new ItemDisplayEntity(new EntitySpawnContext(
                        session, VanillaEntities.ITEM_DISPLAY, 45, UUID.randomUUID(),
                        extensionOverride, Vector3f.ZERO, Vector3f.ZERO, 0.0f, 0.0f, 0.0f, null
                ));
                overridden.spawnEntity();
                assertEquals("test:custom_override", lastOf(drainPackets(context), AddEntityPacket.class).getIdentifier());

                // Disabling integrated pack per session falls back to armor_stand.
                when(session.integratedPackActive()).thenReturn(false);
                ItemDisplayEntity fallback = new ItemDisplayEntity(new EntitySpawnContext(
                        session, VanillaEntities.ITEM_DISPLAY, 46, UUID.randomUUID(),
                        VanillaEntities.ITEM_DISPLAY.defaultBedrockDefinition(),
                        Vector3f.from(2.0f, 64.0f, 4.0f), Vector3f.ZERO, 0.0f, 0.0f, 0.0f, null
                ));
                fallback.spawnEntity();
                assertEquals("minecraft:armor_stand", lastOf(drainPackets(context), AddEntityPacket.class).getIdentifier());
            }
        });
    }

    @Test
    void blockDisplaySupportsVanillaCustomOverridesAirClearAndFallback() {
        GeyserMockContext.mockSession(context -> {
            enableIntegratedPack(context, true);
            registerCustomDisplayEntity();

            GeyserSession session = context.session();
            GeyserBedrockBlock air = new GeyserBedrockBlock(0, NbtMap.builder().putString("name", "minecraft:air").build());
            GeyserBedrockBlock stone = new GeyserBedrockBlock(11, NbtMap.builder().putString("name", "minecraft:stone").build());
            GeyserBedrockBlock rune = new GeyserBedrockBlock(99, NbtMap.builder().putString("name", "testmod:rune").build());
            GeyserBedrockBlock runeAlt = new GeyserBedrockBlock(100, NbtMap.builder().putString("name", "testmod:rune").build());

            BlockMappings blockMappings = mock(BlockMappings.class);
            when(blockMappings.getBedrockAir()).thenReturn(air);
            when(blockMappings.getBedrockBlock(0)).thenReturn(air);
            when(blockMappings.getBedrockBlock(1)).thenReturn(stone);
            when(blockMappings.getBedrockBlock(500)).thenReturn(rune);
            when(blockMappings.getBedrockBlock(501)).thenReturn(runeAlt);
            when(session.getBlockMappings()).thenReturn(blockMappings);

            ItemDefinition stoneDef = mock(ItemDefinition.class);
            when(stoneDef.getIdentifier()).thenReturn("minecraft:stone");
            ItemDefinition dirtDef = mock(ItemDefinition.class);
            when(dirtDef.getIdentifier()).thenReturn("minecraft:dirt");
            ItemDefinition runeItemDef = mock(ItemDefinition.class);
            CustomBlockData customData = mock(CustomBlockData.class);
            CustomBlockState customState = mock(CustomBlockState.class);
            when(customState.block()).thenReturn(customData);
            BlockRegistries.CUSTOM_BLOCK_STATE_OVERRIDES.get().put(500, customState);
            BlockRegistries.CUSTOM_BLOCK_STATE_OVERRIDES.get().put(501, customState);

            Int2ObjectOpenHashMap<ItemDefinition> allDefs = new Int2ObjectOpenHashMap<>();
            allDefs.put(1, stoneDef);
            allDefs.put(2, dirtDef);
            ItemMappings itemMappings = mock(ItemMappings.class);
            when(itemMappings.getDefinition("minecraft:stone")).thenReturn(stoneDef);
            when(itemMappings.getItemDefinitions()).thenReturn(allDefs);
            when(itemMappings.getCustomBlockItemDefinitions()).thenReturn(
                    new Object2ObjectOpenHashMap<>(Map.of(customData, runeItemDef)));
            when(session.getItemMappings()).thenReturn(itemMappings);

            BlockDisplayEntity block = new BlockDisplayEntity(new EntitySpawnContext(
                    session, VanillaEntities.BLOCK_DISPLAY, 81, UUID.randomUUID(),
                    VanillaEntities.BLOCK_DISPLAY.defaultBedrockDefinition(),
                    Vector3f.from(10.0f, 65.0f, 10.0f), Vector3f.ZERO, 0.0f, 0.0f, 0.0f, null
            ));
            block.setDisplayedBlock(new IntEntityMetadata(23, MetadataTypes.BLOCK_STATE, 1));
            block.spawnEntity();

            List<BedrockPacket> spawnPackets = drainPackets(context);
            assertEquals("geyser:display", lastOf(spawnPackets, AddEntityPacket.class).getIdentifier());
            ItemData vanillaHand = lastOf(spawnPackets, MobEquipmentPacket.class).getItem();
            assertEquals(stoneDef, vanillaHand.getDefinition());
            assertNull(vanillaHand.getTag());

            block.setDisplayedBlock(new IntEntityMetadata(23, MetadataTypes.BLOCK_STATE, 500));
            ItemData customHand500 = lastOf(drainPackets(context), MobEquipmentPacket.class).getItem();
            assertEquals(runeItemDef, customHand500.getDefinition());
            assertNotNull(customHand500.getTag());
            String cacheKey500 = customHand500.getTag().getCompound("chargedItem").getString("Name");

            block.setDisplayedBlock(new IntEntityMetadata(23, MetadataTypes.BLOCK_STATE, 501));
            ItemData customHand501 = lastOf(drainPackets(context), MobEquipmentPacket.class).getItem();
            assertNotEquals(cacheKey500, customHand501.getTag().getCompound("chargedItem").getString("Name"));

            block.setDisplayedBlock(new IntEntityMetadata(23, MetadataTypes.BLOCK_STATE, 0));
            assertEquals(ItemData.AIR, lastOf(drainPackets(context), MobEquipmentPacket.class).getItem());

            // Fallback mode uses minecraft:falling_block with EntityDataTypes.BLOCK.
            when(session.integratedPackActive()).thenReturn(false);
            BlockDisplayEntity fallback = new BlockDisplayEntity(new EntitySpawnContext(
                    session, VanillaEntities.BLOCK_DISPLAY, 82, UUID.randomUUID(),
                    VanillaEntities.BLOCK_DISPLAY.defaultBedrockDefinition(),
                    Vector3f.from(1.0f, 64.0f, 1.0f), Vector3f.ZERO, 0.0f, 0.0f, 0.0f, null
            ));
            fallback.setDisplayedBlock(new IntEntityMetadata(23, MetadataTypes.BLOCK_STATE, 1));
            fallback.spawnEntity();

            AddEntityPacket fallbackAdd = lastOf(drainPackets(context), AddEntityPacket.class);
            assertEquals("minecraft:falling_block", fallbackAdd.getIdentifier());
            assertEquals(stone, fallbackAdd.getMetadata().get(EntityDataTypes.BLOCK));
        });
    }

    private static void enableIntegratedPack(GeyserMockContext context, boolean enabled) {
        GeyserConfig.GameplayConfig gameplayConfig = mock(GeyserConfig.GameplayConfig.class);
        when(gameplayConfig.enableIntegratedPack()).thenReturn(enabled);
        when(context.mockOrSpy(GeyserConfig.class).gameplay()).thenReturn(gameplayConfig);
        when(context.session().integratedPackActive()).thenReturn(enabled);
    }

    private static GeyserDefineEntitiesEvent entitiesEvent() {
        return new GeyserDefineEntitiesEvent() {
            @Override
            public Collection<GeyserEntityDefinition> entities() {
                return List.copyOf(Registries.BEDROCK_ENTITY_DEFINITIONS.get().values());
            }

            @Override
            public Collection<CustomEntityDefinition> customEntities() {
                return List.of();
            }

            @Override
            public void register(CustomEntityDefinition def) {
                Registries.BEDROCK_ENTITY_DEFINITIONS.register(def.identifier(), (CustomBedrockEntityDefinition) def);
            }
        };
    }

    private static CustomBedrockEntityDefinition registerCustomDisplayEntity() {
        DisplayEntityProperties.registerEntity(entitiesEvent());
        CustomBedrockEntityDefinition def = (CustomBedrockEntityDefinition) Registries.BEDROCK_ENTITY_DEFINITIONS
                .get(DisplayEntityProperties.DISPLAY_ENTITY_ID);
        DisplayEntityProperties.registerProperties(new GeyserDefineEntityPropertiesEvent() {
            @Override
            public GeyserFloatEntityProperty registerFloatProperty(Identifier id, Identifier p, float min, float max, Float d) {
                FloatProperty fp = new FloatProperty(p, max, min, d);
                def.registeredProperties().add(def.identifier().toString(), fp);
                return fp;
            }

            @Override
            public GeyserIntEntityProperty registerIntegerProperty(Identifier id, Identifier p, int min, int max, Integer d) {
                IntProperty ip = new IntProperty(p, max, min, d);
                def.registeredProperties().add(def.identifier().toString(), ip);
                return ip;
            }

            @Override
            public GeyserBooleanEntityProperty registerBooleanProperty(Identifier id, Identifier p, boolean d) {
                throw new UnsupportedOperationException();
            }

            @Override
            public <E extends Enum<E>> GeyserEnumEntityProperty<E> registerEnumProperty(Identifier id, Identifier p, Class<E> c, E d) {
                throw new UnsupportedOperationException();
            }

            @Override
            public GeyserStringEnumProperty registerEnumProperty(Identifier id, Identifier p, List<String> v, String d) {
                throw new UnsupportedOperationException();
            }

            @Override
            public Collection<GeyserEntityProperty<?>> properties(Identifier id) {
                return List.copyOf(def.registeredProperties().getProperties());
            }
        });
        return def;
    }

    private static List<BedrockPacket> drainPackets(GeyserMockContext context) {
        List<BedrockPacket> drained = new ArrayList<>();
        BedrockPacket packet;
        while ((packet = context.nextPacket()) != null) {
            drained.add(packet);
        }
        return drained;
    }

    private static float floatProp(CustomBedrockEntityDefinition def, List<FloatEntityProperty> props, String name) {
        int idx = def.registeredProperties().getPropertyIndex("geyser:" + name);
        return props.stream().filter(p -> p.getIndex() == idx).map(FloatEntityProperty::getValue).findFirst().orElseThrow();
    }

    private static int intProp(CustomBedrockEntityDefinition def, List<IntEntityProperty> props, String name) {
        int idx = def.registeredProperties().getPropertyIndex("geyser:" + name);
        return props.stream().filter(p -> p.getIndex() == idx).map(IntEntityProperty::getValue).findFirst().orElseThrow();
    }

    private static <T extends BedrockPacket> T lastOf(List<BedrockPacket> packets, Class<T> type) {
        return packets.stream().filter(type::isInstance).map(type::cast).reduce((a, b) -> b).orElseThrow();
    }
}
