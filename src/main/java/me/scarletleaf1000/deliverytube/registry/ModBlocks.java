package me.scarletleaf1000.deliverytube.registry;

import me.scarletleaf1000.deliverytube.Deliverytube;
import me.scarletleaf1000.deliverytube.block.DeliveryTubeBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlocks {

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, Deliverytube.MOD_ID);

    public static final RegistryObject<Block> DELIVERY_TUBE = BLOCKS.register("delivery_tube",
            () -> new DeliveryTubeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN)
                    .strength(1.5f, 6.0f)
                    .noOcclusion()
                    .isViewBlocking((state, level, pos) -> false)));
}
