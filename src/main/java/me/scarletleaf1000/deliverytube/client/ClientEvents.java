package me.scarletleaf1000.deliverytube.client;

import me.scarletleaf1000.deliverytube.Deliverytube;
import me.scarletleaf1000.deliverytube.registry.ModBlockEntities;
import me.scarletleaf1000.deliverytube.registry.ModBlocks;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = Deliverytube.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientEvents {

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(
                ModBlockEntities.DELIVERY_TUBE.get(),
                DeliveryTubeBlockEntityRenderer::new);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() ->
            ItemBlockRenderTypes.setRenderLayer(ModBlocks.DELIVERY_TUBE.get(), RenderType.translucent())
        );
    }
}
