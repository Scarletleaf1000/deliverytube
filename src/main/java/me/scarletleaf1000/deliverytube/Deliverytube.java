package me.scarletleaf1000.deliverytube;

import me.scarletleaf1000.deliverytube.registry.ModBlockEntities;
import me.scarletleaf1000.deliverytube.registry.ModBlocks;
import me.scarletleaf1000.deliverytube.registry.ModItems;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Deliverytube.MOD_ID)
public class Deliverytube {

    public static final String MOD_ID = "deliverytube";

    public Deliverytube() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
    }
}
