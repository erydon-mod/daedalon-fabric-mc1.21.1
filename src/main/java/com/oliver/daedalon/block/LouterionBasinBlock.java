package com.oliver.daedalon.block;

import com.oliver.daedalon.item.LouterionBasinItem;
import com.oliver.daedalon.registry.ModBlocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.Waterloggable;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;

import java.util.List;

/** Shared placement and contained water for the Louterion and Pege. */
public final class LouterionBasinBlock extends FixedDecorBlock implements Waterloggable {
    public static final EnumProperty<TwoSizeDecorBlock.Size> SIZE = TwoSizeDecorBlock.SIZE;
    public static final BooleanProperty WATERLOGGED = Properties.WATERLOGGED;
    public static final float LARGE_SCALE = 2.0F;

    final LouterionBasinGeometry geometry;

    public LouterionBasinBlock(Settings settings) {
        this(settings, Style.LOUTERION_BASIN);
    }

    public LouterionBasinBlock(Settings settings, Style style) {
        super(settings.pistonBehavior(PistonBehavior.BLOCK), style);
        geometry = switch (style) {
            case LOUTERION_BASIN -> LouterionBasinGeometry.LOUTERION;
            case PEGE_FOUNTAIN -> LouterionBasinGeometry.PEGE;
            default -> throw new IllegalArgumentException("Unsupported basin style " + style);
        };
        setDefaultState(getDefaultState().with(SIZE, TwoSizeDecorBlock.Size.SMALL).with(WATERLOGGED, false));
    }

    public List<FountainWaterShape> waterSurfaces() {
        return geometry.surfaces;
    }

    static LouterionBasinGeometry geometry(BlockState state) {
        return ((LouterionBasinBlock) state.getBlock()).geometry;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(SIZE, WATERLOGGED);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        var world = context.getWorld();
        BlockPos pos = context.getBlockPos();
        FluidState fluid = world.getFluidState(pos);
        BlockState state = getDefaultState().with(WATERLOGGED, fluid.getFluid() == Fluids.WATER);
        var properties = context.getStack().get(DataComponentTypes.BLOCK_STATE);
        if (properties != null) {
            state = state.with(SIZE, java.util.Objects.requireNonNullElse(properties.getValue(SIZE), TwoSizeDecorBlock.Size.SMALL));
        }
        return canPlaceAt(state, world, pos) ? state : null;
    }

    @Override
    public boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        if (!isLarge(state)) return true;
        for (BlockPos offset : geometry.largeOffsets) {
            BlockPos cell = pos.add(offset);
            if (world.isOutOfHeightLimit(cell) || !world.getWorldBorder().contains(cell)) return false;
        }
        return true;
    }

    @Override
    public void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState previous, boolean notify) {
        super.onBlockAdded(state, world, pos, previous, notify);
        if (!world.isClient && !previous.isOf(this) && isLarge(state)) occupyParts(world, pos);
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState next, boolean moved) {
        if (!world.isClient) {
            if (next.isOf(this) && isLarge(next)) {
                // Also repairs accessible cells of older Large placements on their next edit.
                occupyParts(world, pos);
            } else if (isLarge(state) && (!isLarge(next) || geometry(next) != geometry)) {
                releaseParts(world, pos);
            }
        }
        super.onStateReplaced(state, world, pos, next, moved);
    }

    @Override
    public ItemActionResult onUseWithItem(net.minecraft.item.ItemStack usedStack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (!world.isClient && isLarge(state)) occupyParts(world, pos);
        return ItemActionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    void occupyParts(World world, BlockPos anchor) {
        FountainBasinPartBlock part = ModBlocks.fountainBasinPart();
        for (BlockPos offset : geometry.largeOffsets) {
            BlockPos cell = anchor.add(offset);
            if (!canCheckPart(world, cell)) continue;
            BlockState existing = world.getBlockState(cell);
            BlockState desired = part.louterionStateForOffset(offset);
            // Older Large saves had no part cells. Restore the accessible pieces
            // without touching occupied cells, forcing chunk loads, or changing water/size.
            if (existing != desired && (existing.isAir() || FountainBasinPartBlock.isOwnedBy(existing, cell, anchor))) {
                world.setBlockState(cell, desired, Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS);
            }
        }
    }

    private static boolean canCheckPart(WorldView world, BlockPos cell) {
        return !world.isOutOfHeightLimit(cell) && world.getWorldBorder().contains(cell) && world.isChunkLoaded(cell);
    }

    private void releaseParts(World world, BlockPos anchor) {
        for (BlockPos offset : geometry.largeOffsets) {
            BlockPos cell = anchor.add(offset);
            if (!canCheckPart(world, cell)) continue;
            BlockState existing = world.getBlockState(cell);
            if (FountainBasinPartBlock.isLouterionPart(existing) && FountainBasinPartBlock.isOwnedBy(existing, cell, anchor)) {
                BlockState released = existing.get(FountainBasinPartBlock.WATERLOGGED)
                        ? Blocks.WATER.getDefaultState() : Blocks.AIR.getDefaultState();
                world.setBlockState(cell, released, Block.NOTIFY_ALL | Block.SKIP_DROPS);
            }
        }
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        boolean wet = state.get(WATERLOGGED);
        return isLarge(state) ? geometry.part(wet, 0, 0, 0) : geometry.outline(false, wet);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return isLarge(state) ? geometry.part(false, 0, 0, 0) : geometry.collision(false);
    }

    @Override
    public ItemStack getPickStack(WorldView world, BlockPos pos, BlockState state) {
        if (isLarge(state) && asItem() instanceof LouterionBasinItem basinItem) {
            return basinItem.largeStack();
        }
        return super.getPickStack(world, pos, state);
    }

    public static boolean isLarge(BlockState state) {
        return state.getBlock() instanceof LouterionBasinBlock && state.get(SIZE) == TwoSizeDecorBlock.Size.LARGE;
    }

    public static VoxelShape fullCollisionShape(BlockState state) {
        return geometry(state).collision(isLarge(state));
    }

    @Override
    public boolean canFillWithFluid(PlayerEntity player, BlockView world, BlockPos pos, BlockState state, Fluid fluid) {
        return !state.get(WATERLOGGED) && fluid == Fluids.WATER;
    }

    @Override
    public boolean tryFillWithFluid(WorldAccess world, BlockPos pos, BlockState state, FluidState fluid) {
        if (!canFillWithFluid(null, world, pos, state, fluid.getFluid())) return false;
        // The contained surface is drawn by the OBJ model. Leave the world fluid empty.
        return world.isClient() || world.setBlockState(pos, state.with(WATERLOGGED, true), Block.NOTIFY_ALL);
    }

    @Override
    public ItemStack tryDrainFluid(PlayerEntity player, WorldAccess world, BlockPos pos, BlockState state) {
        if (!state.get(WATERLOGGED)) return ItemStack.EMPTY;
        if (!world.isClient() && !world.setBlockState(pos, state.with(WATERLOGGED, false), Block.NOTIFY_ALL)) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(Items.WATER_BUCKET);
    }
}
