package me.scarletleaf1000.deliverytube.registry;

import me.scarletleaf1000.deliverytube.Deliverytube;
import me.scarletleaf1000.deliverytube.blockentity.DeliveryTubeBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlockEntities {

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Deliverytube.MOD_ID);

    public static final RegistryObject<BlockEntityType<DeliveryTubeBlockEntity>> DELIVERY_TUBE =
            BLOCK_ENTITIES.register("delivery_tube",
                    () -> BlockEntityType.Builder
                            .of(DeliveryTubeBlockEntity::new, ModBlocks.DELIVERY_TUBE.get())
                            .build(null));
}
