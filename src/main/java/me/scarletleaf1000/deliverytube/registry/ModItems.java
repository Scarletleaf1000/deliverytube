package me.scarletleaf1000.deliverytube.registry;

import me.scarletleaf1000.deliverytube.Deliverytube;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Deliverytube.MOD_ID);

    public static final RegistryObject<Item> DELIVERY_TUBE = ITEMS.register("delivery_tube",
            () -> new BlockItem(ModBlocks.DELIVERY_TUBE.get(), new Item.Properties()));
}
