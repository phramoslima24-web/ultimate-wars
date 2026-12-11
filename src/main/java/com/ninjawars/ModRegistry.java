package com.ninjawars;

import com.ninjawars.entity.NinjaEntity;
import com.ninjawars.mission.MissionBoardBlock;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRegistry {
    private ModRegistry() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, NinjaWarsMod.MODID);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, NinjaWarsMod.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, NinjaWarsMod.MODID);

    public static final RegistryObject<EntityType<NinjaEntity>> NINJA = ENTITIES.register("ninja",
            () -> EntityType.Builder.of(NinjaEntity::new, MobCategory.MISC).sized(0.6f, 1.8f).clientTrackingRange(10).build("ninja"));

    public static final RegistryObject<Block> MISSION_BOARD = BLOCKS.register("mission_board",
            () -> new MissionBoardBlock(BlockBehaviour.Properties.of().strength(2.0f).sound(SoundType.WOOD).noOcclusion()));

    public static final RegistryObject<Item> MISSION_BOARD_ITEM = ITEMS.register("mission_board",
            () -> new BlockItem(MISSION_BOARD.get(), new Item.Properties()));
}
