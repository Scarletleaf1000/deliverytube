package me.scarletleaf1000.deliverytube.block;

import me.scarletleaf1000.deliverytube.blockentity.DeliveryTubeBlockEntity;
import me.scarletleaf1000.deliverytube.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

public class DeliveryTubeBlock extends BaseEntityBlock {

    // Supports horizontal directions + UP so the tube can deliver into a chest above it
    public static final DirectionProperty FACING = DirectionProperty.create("facing",
            Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP);
    public static final BooleanProperty SEALED = BooleanProperty.create("sealed");

    // Valid directions the tube can face (horizontal + up)
    private static final Direction[] VALID_DIRECTIONS = {
            Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP
    };

    // Hitbox shapes
    // Sealed: just the short stub
    private static final VoxelShape SHAPE_SEALED = box(5, 0, 5, 11, 10, 11);
    // UP: full vertical column
    private static final VoxelShape SHAPE_UP = box(5, 0, 5, 11, 16, 11);
    // Horizontal open: stub + arm extending to the chest face. Each is defined for NORTH then rotated.
    // NORTH arm: z 0-5, y 4-10
    private static final VoxelShape SHAPE_NORTH = Shapes.or(
            box(5, 0, 5, 11, 10, 11),   // vertical stub
            box(5, 4, 0, 11, 10, 5));   // arm toward north
    private static final VoxelShape SHAPE_SOUTH = Shapes.or(
            box(5, 0, 5, 11, 10, 11),
            box(5, 4, 11, 11, 10, 16)); // arm toward south
    private static final VoxelShape SHAPE_EAST = Shapes.or(
            box(5, 0, 5, 11, 10, 11),
            box(11, 4, 5, 16, 10, 11)); // arm toward east
    private static final VoxelShape SHAPE_WEST = Shapes.or(
            box(5, 0, 5, 11, 10, 11),
            box(0, 4, 5, 5, 10, 11));   // arm toward west

    public DeliveryTubeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(SEALED, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SEALED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        // Prefer the direction the player is facing, then cycle to find a chest
        Direction preferred = context.getHorizontalDirection().getOpposite();
        // Check all valid directions for a chest; fall back to preferred if none found
        for (Direction dir : VALID_DIRECTIONS) {
            if (hasChestAt(level, pos, dir)) {
                return defaultBlockState().setValue(FACING, dir).setValue(SEALED, false);
            }
        }
        return defaultBlockState().setValue(FACING, preferred).setValue(SEALED, true);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(SEALED)) return SHAPE_SEALED;
        return switch (state.getValue(FACING)) {
            case NORTH -> SHAPE_NORTH;
            case SOUTH -> SHAPE_SOUTH;
            case EAST  -> SHAPE_EAST;
            case WEST  -> SHAPE_WEST;
            case UP    -> SHAPE_UP;
            default    -> SHAPE_SEALED;
        };
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    // Called when a neighbouring block changes (e.g. chest placed or broken)
    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if (level.isClientSide) return;

        Direction facing = state.getValue(FACING);
        BlockPos facedPos = pos.relative(facing);
        boolean currentlySealed = state.getValue(SEALED);

        if (fromPos.equals(facedPos)) {
            boolean hasChest = hasChestAt(level, pos, facing);
            if (hasChest && currentlySealed) {
                // Chest appeared on the faced side — unseal and flush
                level.setBlock(pos, state.setValue(SEALED, false), Block.UPDATE_ALL);
                if (level.getBlockEntity(pos) instanceof DeliveryTubeBlockEntity be) {
                    be.flushStoredItems();
                }
            } else if (!hasChest && !currentlySealed) {
                // Chest removed — check other directions for a chest to reattach to
                for (Direction dir : VALID_DIRECTIONS) {
                    if (hasChestAt(level, pos, dir)) {
                        level.setBlock(pos, state.setValue(FACING, dir).setValue(SEALED, false), Block.UPDATE_ALL);
                        if (level.getBlockEntity(pos) instanceof DeliveryTubeBlockEntity be) {
                            be.flushStoredItems();
                        }
                        return;
                    }
                }
                // No chest found anywhere — seal
                level.setBlock(pos, state.setValue(SEALED, true), Block.UPDATE_ALL);
            }
        } else {
            // A neighbour in a non-faced direction changed — if we're sealed, check if a chest appeared
            if (currentlySealed) {
                for (Direction dir : VALID_DIRECTIONS) {
                    if (hasChestAt(level, pos, dir)) {
                        level.setBlock(pos, state.setValue(FACING, dir).setValue(SEALED, false), Block.UPDATE_ALL);
                        if (level.getBlockEntity(pos) instanceof DeliveryTubeBlockEntity be) {
                            be.flushStoredItems();
                        }
                        return;
                    }
                }
            }
        }
    }

    // Shift-right-click with empty hand: rotate to next direction that has a chest
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;

        if (level.isClientSide) return InteractionResult.SUCCESS;

        Direction current = state.getValue(FACING);

        // Find next direction with a chest, cycling from current through all valid directions
        int startIdx = 0;
        for (int i = 0; i < VALID_DIRECTIONS.length; i++) {
            if (VALID_DIRECTIONS[i] == current) { startIdx = i; break; }
        }

        for (int i = 1; i <= VALID_DIRECTIONS.length; i++) {
            Direction candidate = VALID_DIRECTIONS[(startIdx + i) % VALID_DIRECTIONS.length];
            if (hasChestAt(level, pos, candidate)) {
                BlockState newState = state.setValue(FACING, candidate).setValue(SEALED, false);
                level.setBlock(pos, newState, Block.UPDATE_ALL);
                if (level.getBlockEntity(pos) instanceof DeliveryTubeBlockEntity be) {
                    be.flushStoredItems();
                }
                return InteractionResult.CONSUME;
            }
        }

        // No valid direction found — do nothing
        return InteractionResult.CONSUME;
    }

    // Drop stored items when broken
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof DeliveryTubeBlockEntity be) {
                be.dropStoredItems(level, pos);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DeliveryTubeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.DELIVERY_TUBE.get(),
                level.isClientSide ? DeliveryTubeBlockEntity::clientTick : DeliveryTubeBlockEntity::serverTick);
    }

    // Utility: check if the block in `facing` direction from `pos` is any supported container
    public static boolean hasChestAt(Level level, BlockPos pos, Direction facing) {
        BlockPos target = pos.relative(facing);
        net.minecraft.world.level.block.entity.BlockEntity be = level.getBlockEntity(target);
        if (be == null) return false;
        return be.getCapability(ForgeCapabilities.ITEM_HANDLER, facing.getOpposite()).isPresent()
                || be.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent();
    }

    public static Direction[] getValidDirections() {
        return VALID_DIRECTIONS;
    }
}
