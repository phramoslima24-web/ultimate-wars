package com.ninjawars;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(NinjaWarsMod.MODID)
public class NinjaWarsMod {
    public static final String MODID = "narutoninjawars";

    public NinjaWarsMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModRegistry.ENTITIES.register(bus);
        ModRegistry.BLOCKS.register(bus);
        ModRegistry.ITEMS.register(bus);
    }
}
