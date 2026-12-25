package com.oliver.daedalon.item;

import com.oliver.daedalon.block.CapitalBlock;
import com.oliver.daedalon.block.CapitalPartBlock;
import com.oliver.daedalon.block.FountainBasinBlock;
import com.oliver.daedalon.block.FountainBasinPartBlock;
import com.oliver.daedalon.block.LanternBlock;
import com.oliver.daedalon.block.LanternChainBlock;
import com.oliver.daedalon.block.LanternPartBlock;
import com.oliver.daedalon.block.LanternPlacement;
import com.oliver.daedalon.block.LouterionBasinBlock;
import com.oliver.daedalon.block.MonopterosBlock;
import com.oliver.daedalon.block.MonopterosPartBlock;
import com.oliver.daedalon.block.ObeliskPartBlock;
import com.oliver.daedalon.block.SizedDecorBlock;
import com.oliver.daedalon.block.entity.FountainBasinBlockEntity;
import com.oliver.daedalon.glaux.GlauxBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/** Both pick actions start with the item for the visible object's owner. */
public final class DaedalonBlockPick {
    private static final String COPIED = "daedalon:copied_properties";

    private DaedalonBlockPick() {}

    public static boolean owns(BlockState state) {
        return Registries.BLOCK.getId(state.getBlock()).getNamespace().equals("daedalon");
    }

    public static ItemStack pick(BlockView world, BlockPos hit, BlockState hitState, boolean properties) {
        BlockPos pos = owner(world, hit, hitState);
        if (pos == null) return ItemStack.EMPTY;
        BlockState state = world.getBlockState(pos);
        ItemStack stack = new ItemStack(state.getBlock());
        if (stack.isEmpty() || !properties) return stack;

        NbtCompound values = new NbtCompound();
        for (Property<?> property : state.getProperties()) {
            if (property != Properties.DOUBLE_BLOCK_HALF) writeProperty(values, state, property);
        }
        if (!values.isEmpty()) stack.setSubNbt("BlockStateTag", values);
        if (state.getBlock() instanceof FountainBasinBlock && world.getBlockEntity(pos) instanceof FountainBasinBlockEntity basin) {
            BlockItem.setBlockEntityNbt(stack, basin.getType(), basin.createNbt());
        }
        if (stack.hasNbt()) stack.getOrCreateNbt().putBoolean(COPIED, true);
        return stack;
    }

    private static @Nullable BlockPos owner(BlockView world, BlockPos hit, BlockState state) {
        Block block = state.getBlock();
        if (block instanceof CapitalPartBlock) return CapitalPartBlock.resolveAnchorPos(world, hit, state);
        if (block instanceof MonopterosPartBlock) return MonopterosPartBlock.resolveAnchorPos(world, hit, state);
        if (block instanceof FountainBasinPartBlock) return FountainBasinPartBlock.resolveAnchorPos(world, hit, state);
        if (block instanceof ObeliskPartBlock) return ObeliskPartBlock.resolveAnchorPos(world, hit, state);
        if (block instanceof LanternChainBlock || block instanceof LanternPartBlock) return LanternPlacement.resolveOwner(world, hit);
        if (block instanceof GlauxBlock && state.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            BlockState lower = world.getBlockState(hit.down());
            return lower.isOf(block) && lower.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? hit.down() : null;
        }
        return hit;
    }

    private static <T extends Comparable<T>> void writeProperty(NbtCompound values, BlockState state, Property<T> property) {
        values.putString(property.getName(), property.name(state.get(property)));
    }

    private static <T extends Comparable<T>> BlockState readProperty(NbtCompound values, BlockState state, Property<T> property) {
        if (property == Properties.DOUBLE_BLOCK_HALF || !values.contains(property.getName())) return state;
        return property.parse(values.getString(property.getName())).map(value -> state.with(property, value)).orElse(state);
    }

    public static boolean copied(ItemStack stack) {
        return stack.getNbt() != null && stack.getNbt().getBoolean(COPIED);
    }

    public static boolean requiresFootprintPlacement(ItemStack stack) {
        if (!copied(stack) || !(stack.getItem() instanceof BlockItem item)) return false;
        Block block = item.getBlock();
        return block instanceof GlauxBlock || block instanceof LanternBlock || block instanceof CapitalBlock
                || block instanceof SizedDecorBlock || block instanceof MonopterosBlock
                || block instanceof LouterionBasinBlock || block instanceof FountainBasinBlock;
    }

    /** Check the copied footprint before vanilla writes the anchor or any of its helper blocks. */
    public static @Nullable BlockState placement(Block block, ItemPlacementContext context, @Nullable BlockState ordinary) {
        World world = context.getWorld();
        BlockPos pos = context.getBlockPos();
        BlockState state = ordinary == null ? block.getDefaultState() : ordinary;
        NbtCompound values = context.getStack().getSubNbt("BlockStateTag");
        if (values != null) {
            for (Property<?> property : state.getProperties()) state = readProperty(values, state, property);
        }
        boolean fits;
        if (block instanceof CapitalBlock capital) fits = capital.canChangeSize(world, pos, state);
        else if (block instanceof LanternBlock) fits = LanternBlock.canOccupy(world, pos, state);
        else if (block instanceof MonopterosBlock) fits = MonopterosBlock.canOccupy(world, pos, state);
        else if (block instanceof SizedDecorBlock) fits = SizedDecorBlock.canChangeSize(world, pos, state);
        else if (block instanceof FountainBasinBlock) {
            NbtCompound data = BlockItem.getBlockEntityNbt(context.getStack());
            FountainBasinBlockEntity basin = new FountainBasinBlockEntity(pos, state);
            if (data != null) basin.readNbt(data);
            fits = FountainBasinBlock.canOccupyAssembly(world, pos, state, basin.plinthState(), basin.bowlCount());
        } else fits = ordinary != null;
        return fits ? state : null;
    }
}
