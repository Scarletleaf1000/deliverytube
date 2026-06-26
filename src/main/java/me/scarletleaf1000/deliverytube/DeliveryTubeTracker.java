package me.scarletleaf1000.deliverytube;

import me.scarletleaf1000.deliverytube.blockentity.DeliveryTubeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side registry of all loaded Delivery Tube block entities, keyed by dimension.
 * Block entities register themselves on load and unregister on unload/removal.
 * Used by the /deliver command to locate tubes without iterating internal Minecraft structures.
 */
public class DeliveryTubeTracker {

    private static final Map<ResourceKey<Level>, List<BlockPos>> TUBES = new ConcurrentHashMap<>();

    public static void register(DeliveryTubeBlockEntity be) {
        if (be.getLevel() == null || be.getLevel().isClientSide()) return;
        ResourceKey<Level> dim = be.getLevel().dimension();
        TUBES.computeIfAbsent(dim, k -> Collections.synchronizedList(new ArrayList<>()))
                .add(be.getBlockPos());
    }

    public static void unregister(DeliveryTubeBlockEntity be) {
        if (be.getLevel() == null || be.getLevel().isClientSide()) return;
        ResourceKey<Level> dim = be.getLevel().dimension();
        List<BlockPos> list = TUBES.get(dim);
        if (list != null) list.remove(be.getBlockPos());
    }

    public static List<DeliveryTubeBlockEntity> getTubesInDimension(Level level) {
        List<BlockPos> positions = TUBES.getOrDefault(level.dimension(), List.of());
        List<DeliveryTubeBlockEntity> result = new ArrayList<>();
        for (BlockPos pos : List.copyOf(positions)) {
            if (level.getBlockEntity(pos) instanceof DeliveryTubeBlockEntity tube && !tube.isRemoved()) {
                result.add(tube);
            }
        }
        return result;
    }
}
