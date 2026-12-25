package com.oliver.daedalon.block;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Fills in missing light profiles as old roof chunks become available. */
public final class MonopterosLightUpgrade {
    private static final Map<ServerWorld, Pending> WORLDS = new HashMap<>();

    private MonopterosLightUpgrade() { }

    public static void register() {
        ServerChunkEvents.CHUNK_LOAD.register(MonopterosLightUpgrade::collectLegacyParts);
        ServerTickEvents.END_WORLD_TICK.register(MonopterosLightUpgrade::upgradeReadyParts);
        ServerWorldEvents.UNLOAD.register((server, world) -> WORLDS.remove(world));
    }

    private static boolean isLegacy(BlockState state) {
        return state.getBlock() instanceof MonopterosPartBlock && state.get(MonopterosPartBlock.LIGHT_PROFILE) == 0;
    }

    private static void collectLegacyParts(ServerWorld world, WorldChunk chunk) {
        Pending pending = WORLDS.get(world);
        ChunkPos chunkPos = chunk.getPos();
        if (pending != null) {
            Set<BlockPos> waiting = pending.awaitingOwner.remove(chunkPos.toLong());
            if (waiting != null) pending.ready.addAll(waiting);
        }

        ChunkSection[] sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length; i++) {
            ChunkSection section = sections[i];
            if (section.isEmpty() || !section.hasAny(MonopterosLightUpgrade::isLegacy)) continue;
            if (pending == null) pending = WORLDS.computeIfAbsent(world, ignored -> new Pending());
            int sectionY = world.getBottomY() + i * 16;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        if (isLegacy(section.getBlockState(x, y, z))) {
                            pending.ready.add(new BlockPos(chunkPos.getStartX() + x, sectionY + y, chunkPos.getStartZ() + z));
                        }
                    }
                }
            }
        }
    }

    private static void upgradeReadyParts(ServerWorld world) {
        Pending pending = WORLDS.get(world);
        if (pending == null || pending.ready.isEmpty()) return;
        Set<BlockPos> ready = Set.copyOf(pending.ready);
        pending.ready.clear();
        for (BlockPos pos : ready) {
            if (!world.isChunkLoaded(pos)) continue;
            BlockState part = world.getBlockState(pos);
            if (!isLegacy(part)) continue;
            BlockPos anchor = MonopterosPartBlock.anchorPos(pos, part);
            if (!world.isChunkLoaded(anchor)) {
                pending.awaitingOwner.computeIfAbsent(new ChunkPos(anchor).toLong(), ignored -> new HashSet<>()).add(pos);
                continue;
            }

            BlockState owner = world.getBlockState(anchor);
            if (!(owner.getBlock() instanceof MonopterosBlock)) continue;
            MonopterosBlock.Diameter diameter = owner.get(MonopterosBlock.DIAMETER);
            if (MonopterosGeometry.part(diameter, pos.getX() - anchor.getX(), pos.getY() - anchor.getY(),
                    pos.getZ() - anchor.getZ()).isEmpty()) continue;
            BlockState upgraded = MonopterosPartBlock.withLightProfile(part, diameter);
            world.setBlockState(pos, upgraded, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
        }
    }

    private static final class Pending {
        private final Set<BlockPos> ready = new HashSet<>();
        private final Map<Long, Set<BlockPos>> awaitingOwner = new HashMap<>();
    }
}
