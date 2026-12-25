package com.oliver.daedalon.block;

import net.minecraft.world.WorldView;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** Invisible static collision/selection cells: no block entities, renderer, fluids or ticks. */
public final class MonopterosPartBlock extends Block {
    public static final IntProperty X=IntProperty.of("offset_x",0,8);
    public static final IntProperty Y=IntProperty.of("offset_y",0,5);
    public static final IntProperty Z=IntProperty.of("offset_z",0,8);
    public static final IntProperty LIGHT_PROFILE = IntProperty.of("light_profile", 0, MonopterosBlock.Diameter.values().length);
    public MonopterosPartBlock(Settings settings) {
        // Invisible selection cells never emit breaking debris.
        super(settings.dynamicBounds().noBlockBreakParticles());
        setDefaultState(getDefaultState().with(LIGHT_PROFILE, 0));
    }
    @Override protected void appendProperties(StateManager.Builder<Block,BlockState> builder) { builder.add(X,Y,Z,LIGHT_PROFILE); }
    public BlockState stateForOffset(BlockPos offset) {
        return getDefaultState().with(X,offset.getX()+4).with(Y,offset.getY()).with(Z,offset.getZ()+4);
    }
    BlockState stateForOffset(BlockPos offset, MonopterosBlock.Diameter diameter) {
        return withLightProfile(stateForOffset(offset), diameter);
    }
    static BlockState withLightProfile(BlockState state, MonopterosBlock.Diameter diameter) {
        return state.with(LIGHT_PROFILE, diameter.ordinal() + 1);
    }
    public static BlockPos anchorPos(BlockPos pos,BlockState state) { return pos.add(4-state.get(X),-state.get(Y),4-state.get(Z)); }
    public static BlockPos resolveAnchorPos(BlockView world,BlockPos pos,BlockState state) {
        BlockPos anchor=anchorPos(pos,state);
        BlockState owner = world.getBlockState(anchor);
        return owner.getBlock() instanceof MonopterosBlock
                && !MonopterosGeometry.part(owner.get(MonopterosBlock.DIAMETER),
                state.get(X) - 4, state.get(Y), state.get(Z) - 4).isEmpty() ? anchor : null;
    }
    public static boolean isOwnedBy(BlockState state,BlockPos pos,BlockPos anchor) {
        return state.getBlock() instanceof MonopterosPartBlock && anchorPos(pos,state).equals(anchor);
    }
    public static boolean isOrphaned(BlockView world,BlockPos pos,BlockState state) {
        return state.getBlock() instanceof MonopterosPartBlock && resolveAnchorPos(world,pos,state)==null;
    }
    @Override public VoxelShape getOutlineShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context) {
        BlockState anchor=world.getBlockState(anchorPos(pos,state));
        if (!(anchor.getBlock() instanceof MonopterosBlock)) return VoxelShapes.empty();
        return MonopterosGeometry.part(anchor.get(MonopterosBlock.DIAMETER),state.get(X)-4,state.get(Y),state.get(Z)-4);
    }
    @Override public boolean canReplace(BlockState state,ItemPlacementContext context) {
        // Saved ornament cells have no shape after the crown edit; allow a finial
        // to replace them directly, without requiring a world migration.
        return TallDecorPlacement.placingIntoHelper(context)
                || getOutlineShape(state,context.getWorld(),context.getBlockPos(),ShapeContext.absent()).isEmpty();
    }
    @Override public VoxelShape getCollisionShape(BlockState state,BlockView world,BlockPos pos,ShapeContext context) {
        return getOutlineShape(state,world,pos,context);
    }
    @Override public VoxelShape getCullingShape(BlockState state,BlockView world,BlockPos pos) { return VoxelShapes.empty(); }
    @Override public int getOpacity(BlockState state,BlockView world,BlockPos pos) { return 0; }
    @Override public boolean isTransparent(BlockState state,BlockView world,BlockPos pos) { return true; }
    @Override public boolean hasSidedTransparency(BlockState state) {
        // A mask change should trigger a light update without changing culling or requiring an owner lookup.
        return MonopterosLightOcclusion.canOcclude(state);
    }
    @Override public BlockRenderType getRenderType(BlockState state) { return BlockRenderType.INVISIBLE; }
    @Override public ItemStack getPickStack(WorldView world,BlockPos pos,BlockState state) {
        BlockPos anchor=resolveAnchorPos(world,pos,state);
        return anchor==null ? ItemStack.EMPTY : world.getBlockState(anchor).getBlock().asItem().getDefaultStack();
    }
    @Override public BlockState onBreak(World world,BlockPos pos,BlockState state,PlayerEntity player) {
        if (!world.isClient) {
            BlockPos anchor=resolveAnchorPos(world,pos,state);
            if (anchor!=null) world.breakBlock(anchor,!player.isCreative(),player);
        }
        return super.onBreak(world,pos,state,player);
    }
    @Override public BlockState rotate(BlockState state,BlockRotation rotation) {
        int x=state.get(X)-4,z=state.get(Z)-4;
        return state.with(X,FountainPartOffsetTransform.rotatedX(x,z,rotation)+4)
                .with(Z,FountainPartOffsetTransform.rotatedZ(x,z,rotation)+4);
    }
    @Override public BlockState mirror(BlockState state,BlockMirror mirror) {
        return state.with(X,FountainPartOffsetTransform.mirroredX(state.get(X)-4,mirror)+4)
                .with(Z,FountainPartOffsetTransform.mirroredZ(state.get(Z)-4,mirror)+4);
    }
}
