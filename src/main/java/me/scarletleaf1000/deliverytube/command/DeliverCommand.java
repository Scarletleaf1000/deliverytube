package me.scarletleaf1000.deliverytube.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.scarletleaf1000.deliverytube.DeliveryTubeTracker;
import me.scarletleaf1000.deliverytube.blockentity.DeliveryTubeBlockEntity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Registers the /deliver command.
 *
 * Usage: /deliver <item>{nbt} <count>
 * Permission: operator level 2 (FTB Quests command rewards use op commands)
 *
 * Delivers the specified item+count to every Delivery Tube block entity in the current world.
 * Pack intent: typically only one tube exists per world in The Clockwork Commission,
 * but all tubes in the dimension receive the delivery for flexibility.
 */
public class DeliverCommand {

    /**
     * Registration using the RegistryAccess-aware builder.
     * Called from ModEvents on the RegisterCommandsEvent.
     */
    public static void registerWithAccess(CommandDispatcher<CommandSourceStack> dispatcher,
                                          net.minecraft.commands.CommandBuildContext buildContext) {
        dispatcher.register(
                Commands.literal("deliver")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("item", ItemArgument.item(buildContext))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                        .executes(ctx -> executeDeliver(ctx,
                                                ItemArgument.getItem(ctx, "item"),
                                                IntegerArgumentType.getInteger(ctx, "count"))))
                                .executes(ctx -> executeDeliver(ctx,
                                        ItemArgument.getItem(ctx, "item"), 1))));
    }

    private static int executeDeliver(CommandContext<CommandSourceStack> ctx,
                                      ItemInput itemInput, int count) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();

        ItemStack template;
        try {
            template = itemInput.createItemStack(count, false);
        } catch (CommandSyntaxException e) {
            source.sendFailure(Component.literal("Invalid item: " + e.getMessage()));
            return 0;
        }

        // Collect all Delivery Tube block entities in this dimension.
        // Pack intent: typically only one tube exists per world in The Clockwork Commission.
        List<DeliveryTubeBlockEntity> tubes = DeliveryTubeTracker.getTubesInDimension(level);

        if (tubes.isEmpty()) {
            source.sendFailure(Component.literal("No Delivery Tubes found in this dimension."));
            return 0;
        }

        for (DeliveryTubeBlockEntity tube : tubes) {
            tube.deliver(template.copy());
        }

        source.sendSuccess(() -> Component.literal(
                "Delivered " + template.getCount() + "x " +
                        template.getHoverName().getString() + " to " + tubes.size() + " tube(s)."), true);

        return tubes.size();
    }
}
