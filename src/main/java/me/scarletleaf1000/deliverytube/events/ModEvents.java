package me.scarletleaf1000.deliverytube.events;

import me.scarletleaf1000.deliverytube.Deliverytube;
import me.scarletleaf1000.deliverytube.command.DeliverCommand;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Deliverytube.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ModEvents {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        DeliverCommand.registerWithAccess(event.getDispatcher(), event.getBuildContext());
    }
}
