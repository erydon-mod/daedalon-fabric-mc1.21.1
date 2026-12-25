package com.oliver.daedalon.block;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Property;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;

/** Optional ERYDON support detection without a compile-time dependency on ERYDON. */
public final class CapitalSupportPlacement {
    private static final java.util.Map<Block, ColumnSupport> TRANSITIONS =
            new java.util.concurrent.ConcurrentHashMap<>();
    private CapitalSupportPlacement() {}

    /** One support read, or four for a double capital; never a render/light-thread world query. */
    public static BlockState fitted(BlockState capital, BlockView world, BlockPos anchor) {
        int width = capital.get(CapitalBlock.SIZE) == CapitalBlock.Size.DOUBLE ? 2 : 1;
        BlockState first = world.getBlockState(anchor.down());
        ColumnSupport column = TRANSITIONS.computeIfAbsent(first.getBlock(), CapitalSupportPlacement::transitionFor);
        CapitalTransition transition = column.transition(first);
        if (width == 1) {
            transition = column.orientedShaft(first, transition);
            CapitalTransition previous = capital.get(CapitalBlock.SUPPORT);
            if (transition != previous && capital.getBlock() instanceof CapitalBlock block) {
                capital = capital.with(block.orientationProperty(),
                        transition.fitOrientation(previous, block.orientation(capital)));
            }
        } else if (transition.isPilaster()) {
            transition = CapitalTransition.NONE;
        } else if (transition != CapitalTransition.NONE) {
            for (int x = 0; x < width; x++) for (int z = 0; z < width; z++) {
                if (x + z > 0) {
                    BlockState next = world.getBlockState(anchor.add(x, -1, z));
                    if (!next.isOf(first.getBlock()) || column.transition(next) != transition) transition = CapitalTransition.NONE;
                }
            }
        }
        return capital.with(CapitalBlock.SUPPORT, transition);
    }

    // Earlier releases store the same two end flags but leave a bare shaft straight.
    private static final class WholeColumnRotation {
        static final boolean AVAILABLE = FabricLoader.getInstance().getModContainer("erydon")
                .map(mod -> supportsRotation(mod.getMetadata().getCustomValue("erydon:whole_column_rotation")))
                .orElse(false);
    }

    static boolean supportsRotation(CustomValue value) {
        return value != null && value.getType() == CustomValue.CvType.BOOLEAN && value.getAsBoolean();
    }

    private static ColumnSupport transitionFor(Block block) {
        Identifier id = Registries.BLOCK.getId(block);
        if (!"erydon".equals(id.getNamespace())) return new ColumnSupport(CapitalTransition.NONE, null, null, null, null, null);
        CapitalTransition head = id.getPath().endsWith("_column_square") ? CapitalTransition.SQUARE
                : id.getPath().endsWith("_column_gothic") ? CapitalTransition.GOTHIC : CapitalTransition.NONE;
        var schema = block.getStateManager();
        DirectionProperty facing = id.getPath().endsWith("_column_circular_pilaster")
                && schema.getProperty("facing") instanceof DirectionProperty d
                && d.getValues().equals(Properties.HORIZONTAL_FACING.getValues()) ? d : null;
        var part = schema.getProperty("part");
        // Only a structural discriminator is evidence of a bare non-head part.
        if (facing != null && !(part instanceof EnumProperty<?> && part.parse("capital").isPresent())) part = null;
        boolean rotates = head != CapitalTransition.NONE && WholeColumnRotation.AVAILABLE;
        return new ColumnSupport(head, part, schema.getProperty("capital"), facing,
                rotates ? schema.getProperty("capital_orientation") : null,
                rotates ? schema.getProperty("base_orientation") : null);
    }

    private record ColumnSupport(CapitalTransition head, Property<?> part, Property<?> capital, DirectionProperty facing,
                                 Property<?> capitalTurn, Property<?> baseTurn) {
        CapitalTransition orientedShaft(BlockState support, CapitalTransition transition) {
            if (transition != CapitalTransition.SQUARE_SHAFT && transition != CapitalTransition.GOTHIC_SHAFT)
                return transition;
            // Match ERYDON's interpretation of older saves with independently turned ends.
            boolean turned = capitalTurn != null && "diagonal".equals(namedValue(support, capitalTurn))
                    || baseTurn != null && "diagonal".equals(namedValue(support, baseTurn));
            return turned ? transition.turnedShaft() : transition;
        }

        CapitalTransition transition(BlockState state) {
            if (head == CapitalTransition.NONE && facing == null) return head;
            boolean shaft = part != null && !"capital".equals(namedValue(state, part))
                    || capital != null && "none".equals(namedValue(state, capital));
            if (facing != null) return shaft ? CapitalTransition.pilaster(state.get(facing)) : CapitalTransition.NONE;
            return !shaft ? head : head == CapitalTransition.SQUARE
                    ? CapitalTransition.SQUARE_SHAFT : CapitalTransition.GOTHIC_SHAFT;
        }
    }

    private static String namedValue(BlockState state, Property<?> property) {
        Object value = state.getEntries().get(property);
        return value instanceof StringIdentifiable named ? named.asString() : "";
    }

    public static ItemPlacementContext redirect(ItemPlacementContext context, Block block) {
        if (!(block instanceof CapitalBlock) || context.getSide() != Direction.UP) return context;
        BlockPos target = context.getBlockPos();
        BlockPos anchor = largeColumnAnchor(context.getWorld(), target);
        if (anchor == null || anchor.equals(target)) return context;
        BlockHitResult alignedHit = new BlockHitResult(
                new Vec3d(anchor.getX() + 0.5, target.getY(), anchor.getZ() + 0.5),
                Direction.UP, anchor.down(), false);
        return new AlignedPlacementContext(context, alignedHit);
    }

    public static boolean isLargeColumnTop(BlockView world, BlockPos target) {
        return largeColumnAnchor(world, target) != null;
    }

    private static BlockPos largeColumnAnchor(BlockView world, BlockPos target) {
        BlockPos supportPos = target.down();
        BlockState selected = world.getBlockState(supportPos);
        Identifier id = Registries.BLOCK.getId(selected.getBlock());
        if (!"erydon".equals(id.getNamespace()) || !id.getPath().endsWith("_column_circular_double")
                || !"capital_upper".equals(section(selected))) return null;
        Integer x = quadrant(selected, "part_x"), z = quadrant(selected, "part_z");
        if (x == null || z == null) return null;
        BlockPos anchor = target.add(-x, 0, -z);
        for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
            BlockPos cell = anchor.add(dx, -1, dz);
            BlockState state = world.getBlockState(cell);
            if (!state.isOf(selected.getBlock()) || !"capital_upper".equals(section(state))
                    || !Integer.valueOf(dx).equals(quadrant(state, "part_x"))
                    || !Integer.valueOf(dz).equals(quadrant(state, "part_z"))) return null;
            if (world.getBlockState(cell.up()).isOf(selected.getBlock())) return null;
        }
        return anchor;
    }

    private static Integer quadrant(BlockState state, String name) {
        Property<?> property = state.getBlock().getStateManager().getProperty(name);
        return property instanceof IntProperty integer ? state.get(integer) : null;
    }

    private static String section(BlockState state) {
        Property<?> property = state.getBlock().getStateManager().getProperty("section");
        Object value = property == null ? null : state.getEntries().get(property);
        return value instanceof StringIdentifiable named ? named.asString() : "";
    }

    private static final class AlignedPlacementContext extends ItemPlacementContext {
        private AlignedPlacementContext(ItemPlacementContext original, BlockHitResult hit) {
            super(original.getWorld(), original.getPlayer(), original.getHand(), original.getStack(), hit);
            this.canReplaceExisting = false;
        }
    }
}
