package com.oliver.daedalon.client.compat;

import com.oliver.daedalon.block.CapitalBlock;
import com.oliver.daedalon.block.CapitalPartBlock;
import com.oliver.daedalon.registry.ModBlocks;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.function.UnaryOperator;

/** Restore the canonical lower north-west control cell after Axiom transforms a complete double capital. */
public final class AxiomCapitalFootprint {
    private AxiomCapitalFootprint() {}

    public interface Region {
        BlockState getBlockStateOrNull(int x, int y, int z);
        void addBlock(int x, int y, int z, BlockState state);
    }

    public static BlockPos turn(BlockPos p, Direction.Axis axis, int quarters) {
        for (int i = Math.floorMod(quarters, 4); i > 0; i--) {
            int x = p.getX(), y = p.getY(), z = p.getZ();
            p = switch (axis) {
                case X -> new BlockPos(x, -z, y);
                case Y -> new BlockPos(z, y, -x);
                case Z -> new BlockPos(-y, x, z);
            };
        }
        return p;
    }

    public static BlockPos flip(BlockPos p, Direction.Axis axis) {
        return switch (axis) {
            case X -> new BlockPos(-p.getX(), p.getY(), p.getZ());
            case Y -> new BlockPos(p.getX(), -p.getY(), p.getZ());
            case Z -> new BlockPos(p.getX(), p.getY(), -p.getZ());
        };
    }

    public static void restore(BlockPos sourceAnchor, Region source, Region output, UnaryOperator<BlockPos> transform) {
        for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            if (x + y + z == 0) continue;
            BlockPos cell = sourceAnchor.add(x, y, z);
            BlockState state = source.getBlockStateOrNull(cell.getX(), cell.getY(), cell.getZ());
            if (state == null || !CapitalPartBlock.isOwnedBy(state, cell, sourceAnchor)) return;
        }
        BlockPos old = transform.apply(sourceAnchor);
        BlockPos opposite = transform.apply(sourceAnchor.add(1,1,1));
        BlockPos anchor = new BlockPos(Math.min(old.getX(), opposite.getX()), Math.min(old.getY(), opposite.getY()),
                Math.min(old.getZ(), opposite.getZ()));
        BlockState capital = output.getBlockStateOrNull(old.getX(), old.getY(), old.getZ());
        if (capital == null || !(capital.getBlock() instanceof CapitalBlock) || capital.get(CapitalBlock.SIZE) != CapitalBlock.Size.DOUBLE) return;
        for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            BlockPos cell = anchor.add(x, y, z);
            BlockState expected = x + y + z == 0 ? capital : ModBlocks.capitalPart().stateForOffset(x, y, z);
            if (output.getBlockStateOrNull(cell.getX(), cell.getY(), cell.getZ()) != expected)
                output.addBlock(cell.getX(), cell.getY(), cell.getZ(), expected);
        }
    }
}
