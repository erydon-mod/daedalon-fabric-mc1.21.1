package com.oliver.daedalon.block;

import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.IdentityHashMap;
import java.util.Map;

/** Direct editor writes skip Block callbacks. Resolve final runs once the paste has settled. */
public final class EntasisSectionUpdates {
    // One bit per Y in a single 16-cell vertical strip. Keep large fills out of a single tick.
    private static final int STRIPS_PER_TICK = 256;
    private static final Map<ServerWorld, EntasisSectionUpdates> PENDING = new IdentityHashMap<>();
    private final Long2IntLinkedOpenHashMap strips = new Long2IntLinkedOpenHashMap();
    private boolean applying;

    private EntasisSectionUpdates() { }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(EntasisSectionUpdates::flush);
        ServerWorldEvents.UNLOAD.register((server, world) -> PENDING.remove(world));
    }

    public static void changed(ServerWorld world, int x, int y, int z) {
        var server = world.getServer();
        if (!server.isOnThread()) {
            server.execute(() -> changed(world, x, y, z));
            return;
        }
        var queue = PENDING.computeIfAbsent(world, ignored -> new EntasisSectionUpdates());
        if (queue.applying) return;
        long key = BlockPos.asLong(x, y & ~15, z);
        queue.strips.put(key, queue.strips.get(key) | (1 << (y & 15)));
    }

    private static void flush(ServerWorld world) {
        var queue = PENDING.get(world);
        if (queue == null) return;
        queue.applying = true;
        try {
            for (int i = 0; i < STRIPS_PER_TICK && !queue.strips.isEmpty(); i++) {
                long key = queue.strips.firstLongKey();
                int mask = queue.strips.removeFirstInt();
                BlockPos strip = BlockPos.fromLong(key);
                if (!world.isChunkLoaded(strip)) continue;
                while (mask != 0) {
                    int start = Integer.numberOfTrailingZeros(mask);
                    int length = Integer.numberOfTrailingZeros(~(mask >>> start));
                    EntasisColumnBlock.refreshEditedRange(world, strip.up(start), length);
                    mask &= -1 << (start + length);
                }
            }
        } finally {
            queue.applying = false;
            if (queue.strips.isEmpty()) PENDING.remove(world);
        }
    }
}
