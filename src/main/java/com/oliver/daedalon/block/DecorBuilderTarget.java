package com.oliver.daedalon.block;

import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/** Supplements Axiom's resident-only Builder Tools ray with the existing sparse decor index. */
public final class DecorBuilderTarget {
    private static final int MAX_STEPS = 3000;
    private final BlockView view;
    private final Vec3d start, direction;
    private final BlockHitResult original, limit;
    private final boolean checkBlockers;
    private int steps;

    private DecorBuilderTarget(BlockView view, Vec3d start, Vec3d direction, BlockHitResult original) {
        this.view = view;
        this.start = start;
        this.direction = direction;
        this.original = original;
        limit = original.getType() == HitResult.Type.BLOCK ? original : null;
        // Axiom can hit an extended owner outline before visiting the cell containing
        // that surface. Only in that case can it have skipped a closer resident.
        checkBlockers = limit != null && !DecorOverhangs.contains(limit.getBlockPos(), limit.getPos())
                && DecorOverhangs.candidate(view.getBlockState(limit.getBlockPos()));
    }

    public static BlockHitResult resolve(BlockView view, Vec3d start, Vec3d direction, BlockHitResult original) {
        if (!FinialRaycast.active(view)) return original;
        direction = direction.normalize();
        // Match Axiom's entry from above or below build height. Its displayed
        // 64-block miss is a cursor position, not the end of a Builder Tools ray.
        if (start.y < view.getBottomY() || start.y >= view.getTopY()) {
            boolean below = start.y < view.getBottomY();
            if (below ? direction.y <= 0 : direction.y >= 0) return original;
            double entry = below ? view.getBottomY() + .01 : view.getTopY() - .01;
            start = start.add(direction.multiply((entry - start.y) / direction.y));
        }
        var ray = new DecorBuilderTarget(view, start, direction, original);
        double length = ray.limit == null ? MAX_STEPS : start.distanceTo(original.getPos()) + 1;
        return BlockView.raycast(start, start.add(direction.multiply(length)), ray,
                DecorBuilderTarget::visit, r -> r.original);
    }

    private BlockHitResult visit(BlockPos cell) {
        if (steps++ > MAX_STEPS || view.isOutOfHeightLimit(cell)
                || view instanceof World world && !world.isChunkLoaded(cell)) return original;
        long[] owners = FinialRaycast.owners(view, cell.asLong());
        if (owners.length == 0 && !checkBlockers) return null;

        var state = view.getBlockState(cell);
        // VoxelShape uses 0.1% of the ray for its inside test. End just beyond
        // this cell so a long miss cannot move the eye past a nearby surface.
        Vec3d end = start.add(direction.multiply(steps + 2));
        BlockHitResult best = limit;
        if (checkBlockers && steps > 1 && !state.isAir() && !cell.equals(limit.getBlockPos())) {
            var hit = state.getOutlineShape(view, cell).raycast(start, end, cell);
            if (hit != null && DecorOverhangs.contains(cell, hit.getPos())
                    && hit.getPos().squaredDistanceTo(start) <= limit.getPos().squaredDistanceTo(start))
                best = hit.withBlockPos(cell.toImmutable());
        }
        best = DecorOverhangs.closestOwner(view, start, end, cell, state, best, null, owners, RaycastContext.ShapeType.OUTLINE);
        return best == limit ? null : best;
    }
}
