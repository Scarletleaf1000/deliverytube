package me.scarletleaf1000.deliverytube.blockentity;

import me.scarletleaf1000.deliverytube.DeliveryTubeTracker;
import me.scarletleaf1000.deliverytube.block.DeliveryTubeBlock;
import me.scarletleaf1000.deliverytube.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Block entity for the Delivery Tube.
 *
 * Pack intent: there will typically be only one tube per world in The Clockwork Commission,
 * but this implementation supports any number for flexibility.
 *
 * Stores items internally when sealed (no adjacent chest on the faced side).
 * Tracks an active delivery animation for client-side rendering.
 */
public class DeliveryTubeBlockEntity extends BlockEntity {

    // --- Stored items (sealed state) ---
    private final NonNullList<ItemStack> storedItems = NonNullList.create();

    // --- Delivery animation state (synced to client via NBT on save/load, driven by ticks) ---
    // A pending delivery queue for server side
    private final Deque<DeliveryEntry> deliveryQueue = new ArrayDeque<>();

    // Current animation item visible to client renderer
    public ItemStack animatingItem = ItemStack.EMPTY;
    // 0.0 = bottom of tube, 1.0 = arrived at chest. -1 = no animation
    public float animationProgress = -1f;
    // Total ticks for the animation (30 ticks = 1.5 seconds)
    public static final int ANIMATION_TICKS = 30;
    private int animationTimer = 0;

    // Previous animation progress for interpolation
    public float prevAnimationProgress = -1f;

    public DeliveryTubeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DELIVERY_TUBE.get(), pos, state);
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        DeliveryTubeTracker.register(this);
    }

    @Override
    public void setRemoved() {
        DeliveryTubeTracker.unregister(this);
        super.setRemoved();
    }

    // -----------------------------------------------------------------------
    // Delivery API (called from server side by /deliver command)
    // -----------------------------------------------------------------------

    /**
     * Deliver an item to this tube. If unsealed, queues the animation and deposits into the chest.
     * If sealed, stores the item internally.
     */
    public void deliver(ItemStack stack) {
        if (level == null || level.isClientSide) return;

        boolean sealed = getBlockState().getValue(DeliveryTubeBlock.SEALED);
        if (sealed) {
            storedItems.add(stack.copy());
            setChanged();
        } else {
            deliveryQueue.add(new DeliveryEntry(stack.copy()));
            setChanged();
        }
    }

    /**
     * When a chest appears on the faced side, deposit all stored items into it (with animation),
     * then clear the internal store.
     */
    public void flushStoredItems() {
        if (level == null || level.isClientSide) return;
        for (ItemStack stack : storedItems) {
            deliveryQueue.add(new DeliveryEntry(stack.copy()));
        }
        storedItems.clear();
        setChanged();
    }

    /**
     * Drop stored items as entities into the world when the block is broken.
     */
    public void dropStoredItems(Level level, BlockPos pos) {
        for (ItemStack stack : storedItems) {
            double x = pos.getX() + 0.5;
            double y = pos.getY() + 0.5;
            double z = pos.getZ() + 0.5;
            ItemEntity entity = new ItemEntity(level, x, y, z, stack.copy());
            level.addFreshEntity(entity);
        }
        storedItems.clear();

        // Also drop items currently animating
        if (!animatingItem.isEmpty()) {
            ItemEntity entity = new ItemEntity(level,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    animatingItem.copy());
            level.addFreshEntity(entity);
            animatingItem = ItemStack.EMPTY;
        }

        // Drop anything remaining in queue
        for (DeliveryEntry entry : deliveryQueue) {
            ItemEntity entity = new ItemEntity(level,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    entry.stack.copy());
            level.addFreshEntity(entity);
        }
        deliveryQueue.clear();
    }

    // -----------------------------------------------------------------------
    // Ticking
    // -----------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, DeliveryTubeBlockEntity be) {
        // Start next queued delivery
        if (be.animationTimer <= 0 && !be.deliveryQueue.isEmpty()) {
            DeliveryEntry next = be.deliveryQueue.poll();
            be.animatingItem = next.stack.copy();
            be.animationTimer = ANIMATION_TICKS;
            be.animationProgress = 0f;
            be.setChanged();
            level.sendBlockUpdated(pos, state, state, 2);
        }

        if (be.animationTimer > 0) {
            be.animationTimer--;
            be.animationProgress = 1f - (be.animationTimer / (float) ANIMATION_TICKS);

            if (be.animationTimer == 0) {
                // Animation complete — deposit item into container
                be.depositItem(be.animatingItem, level, pos, state);
                be.animatingItem = ItemStack.EMPTY;
                be.animationProgress = -1f;
                be.setChanged();
                level.sendBlockUpdated(pos, state, state, 2);
            } else {
                // Sync animation progress to clients every tick
                level.sendBlockUpdated(pos, state, state, 2);
            }
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, DeliveryTubeBlockEntity be) {
        be.prevAnimationProgress = be.animationProgress;
    }

    private void depositItem(ItemStack stack, Level level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(DeliveryTubeBlock.FACING);
        BlockPos targetPos = pos.relative(facing);
        BlockEntity targetBE = level.getBlockEntity(targetPos);
        if (targetBE == null) return;

        // Try the facing side first (e.g. the side of the container facing the tube),
        // then fall back to null (any side). Covers chests, barrels, shulker boxes, etc.
        net.minecraftforge.items.IItemHandler handler =
                targetBE.getCapability(ForgeCapabilities.ITEM_HANDLER, facing.getOpposite())
                        .orElse(targetBE.getCapability(ForgeCapabilities.ITEM_HANDLER)
                                .orElse(null));

        if (handler != null) {
            ItemStack remaining = ItemHandlerHelper.insertItemStacked(handler, stack.copy(), false);
            if (!remaining.isEmpty()) {
                double x = targetPos.getX() + 0.5;
                double y = targetPos.getY() + 1.0;
                double z = targetPos.getZ() + 0.5;
                level.addFreshEntity(new ItemEntity(level, x, y, z, remaining));
            }
        }
        // Spawn a small poof particle at the chest entrance (server-side broadcast)
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    net.minecraft.core.particles.ParticleTypes.POOF,
                    targetPos.getX() + 0.5,
                    targetPos.getY() + 0.8,
                    targetPos.getZ() + 0.5,
                    3, 0.1, 0.1, 0.1, 0.01);
        }
    }

    // -----------------------------------------------------------------------
    // NBT serialization
    // -----------------------------------------------------------------------

    @Override
    public void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);

        // Save stored items
        ListTag storedList = new ListTag();
        for (ItemStack stack : storedItems) {
            storedList.add(stack.save(new CompoundTag()));
        }
        tag.put("StoredItems", storedList);

        // Save animating item
        if (!animatingItem.isEmpty()) {
            tag.put("AnimatingItem", animatingItem.save(new CompoundTag()));
            tag.putInt("AnimationTimer", animationTimer);
            tag.putFloat("AnimationProgress", animationProgress);
        }

        // Save delivery queue
        ListTag queueList = new ListTag();
        for (DeliveryEntry entry : deliveryQueue) {
            queueList.add(entry.stack.save(new CompoundTag()));
        }
        tag.put("DeliveryQueue", queueList);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);

        storedItems.clear();
        ListTag storedList = tag.getList("StoredItems", Tag.TAG_COMPOUND);
        for (int i = 0; i < storedList.size(); i++) {
            storedItems.add(ItemStack.of(storedList.getCompound(i)));
        }

        if (tag.contains("AnimatingItem")) {
            animatingItem = ItemStack.of(tag.getCompound("AnimatingItem"));
            animationTimer = tag.getInt("AnimationTimer");
            animationProgress = tag.getFloat("AnimationProgress");
        } else {
            animatingItem = ItemStack.EMPTY;
            animationTimer = 0;
            animationProgress = -1f;
        }
        prevAnimationProgress = animationProgress;

        deliveryQueue.clear();
        ListTag queueList = tag.getList("DeliveryQueue", Tag.TAG_COMPOUND);
        for (int i = 0; i < queueList.size(); i++) {
            deliveryQueue.add(new DeliveryEntry(ItemStack.of(queueList.getCompound(i))));
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    // -----------------------------------------------------------------------
    // Inner types
    // -----------------------------------------------------------------------

    private static class DeliveryEntry {
        final ItemStack stack;
        DeliveryEntry(ItemStack stack) { this.stack = stack; }
    }
}
