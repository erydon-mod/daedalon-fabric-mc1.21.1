package com.oliver.daedalon.client.fountain;

import com.oliver.daedalon.block.FountainBasinBlock;
import com.oliver.daedalon.block.entity.FountainBasinBlockEntity;
import com.oliver.daedalon.registry.ModParticles;
import com.oliver.daedalon.client.FountainParticleOption;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.color.world.BiomeColors;
import net.minecraft.client.option.ParticlesMode;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;

import java.util.ArrayList;

/** Client-only visual test. No server ticker, fluid updates, or block/chunk searches. */
public final class FountainParticles {
    static final int MAX_PARTICLES = 768;
    // Longest tested assembly needs at most 308 slots at full cadence, including splashes.
    static final int MAX_PER_FOUNTAIN = 320;
    static final int MAX_SPAWNS_PER_TICK = 48;
    static final int MAX_SOURCE_CHECKS = 64;
    private static final double RANGE_SQUARED = 32 * 32;
    private static final ArrayList<Source> SOURCES = new ArrayList<>();
    private static final ArrayList<Drop> DROPS = new ArrayList<>();
    private static final ArrayList<FountainSound> SOUNDS = new ArrayList<>(8);
    private static int soundCursor;
    private static ClientWorld world;
    private static SpriteProvider sprites;
    private static int cursor;
    private static long tick;
    private static FountainParticleBudget budget = FountainParticleBudget.NORMAL;

    private FountainParticles() { }

    public static void register() {
        ParticleFactoryRegistry.getInstance().register(ModParticles.FOUNTAIN_DROP, provider -> {
            sprites = provider;
            // The controller supplies the receiving pool; do not spawn orphan particles via /particle.
            return (type, particleWorld, x, y, z, vx, vy, vz) -> null;
        });
        ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, loadedWorld) -> {
            if (entity instanceof FountainBasinBlockEntity basin) {
                MinecraftClient client = MinecraftClient.getInstance();
                client.execute(() -> {
                    if (client.world != loadedWorld || basin.isRemoved()) return;
                    useWorld(loadedWorld);
                    for (Source source : SOURCES) if (source.basin == basin) return;
                    SOURCES.add(new Source(basin));
                });
            }
        });
        ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((entity, unloadedWorld) -> {
            if (entity instanceof FountainBasinBlockEntity basin) {
                MinecraftClient.getInstance().execute(() -> {
                    if (world != unloadedWorld) return;
                    SOURCES.removeIf(source -> {
                        if (source.basin != basin) return false;
                        source.valid = false;
                        return true;
                    });
                });
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            // The network callback for a departed world can arrive after the next connection has loaded.
            if (client.world == null || client.getNetworkHandler() == handler) useWorld(null);
        }));
        ClientTickEvents.END_CLIENT_TICK.register(FountainParticles::tick);
    }

    private static void useWorld(ClientWorld next) {
        if (world == next) return;
        for (FountainSound sound : SOUNDS) MinecraftClient.getInstance().getSoundManager().stop(sound);
        SOUNDS.clear();
        for (Drop drop : DROPS) drop.particle.markDead();
        DROPS.clear();
        SOURCES.clear();
        cursor = 0;
        world = next;
    }

    private static void tick(MinecraftClient client) {
        useWorld(client.world);
        if (world == null || client.isPaused()) return;
        tick++;
        updateSounds(client);
        ParticlesMode mode = client.options.getParticles().getValue();
        FountainParticleBudget selected = FountainParticleBudget.select(FountainParticleOption.isHigh());
        if (selected != budget) {
            if (selected == FountainParticleBudget.NORMAL) {
                // Switching down immediately releases the extra particles and storage.
                for (Drop drop : DROPS) {
                    drop.particle.markDead();
                    drop.source.live--;
                }
                DROPS.clear();
                DROPS.trimToSize();
            }
            budget = selected;
        }
        // Also retire detached particles after resource reloads, when the vanilla manager may
        // discard them without ticking/marking them dead. The retained list always stays bounded.
        DROPS.removeIf(drop -> {
            if (drop.particle.isAlive() && drop.source.matches()
                    && drop.generation == drop.source.generation
                    && tick - drop.born < FountainSprayPlan.MAX_AGE
                    && mode != ParticlesMode.MINIMAL) return false;
            drop.particle.markDead();
            drop.source.live--;
            return true;
        });
        if (sprites == null || client.getCameraEntity() == null || mode == ParticlesMode.MINIMAL
                || (mode == ParticlesMode.DECREASED && (tick & 1) != 0)) return;

        int remaining = budget.spawnLimit(mode == ParticlesMode.DECREASED);
        int checks = Math.min(SOURCES.size(), MAX_SOURCE_CHECKS);
        for (int i = 0; i < checks && !SOURCES.isEmpty()
                && remaining > 0 && DROPS.size() < budget.maxParticles(); i++) {
            if (cursor >= SOURCES.size()) cursor = 0;
            Source source = SOURCES.get(cursor++);
            if (!source.valid || source.basin.isRemoved()) {
                source.valid = false;
                SOURCES.remove(--cursor);
                continue;
            }
            var pos = source.basin.getPos();
            if (client.getCameraEntity().squaredDistanceTo(pos.getX() + 0.5,
                    pos.getY() + 2, pos.getZ() + 0.5) > RANGE_SQUARED) continue;
            BlockState state = source.basin.getCachedState();
            if (!(state.getBlock() instanceof FountainBasinBlock basinBlock)
                    || !state.get(FountainBasinBlock.WATERLOGGED) || source.basin.bowlCount() == 0) continue;
            if (!source.matches() || source.plan == null) {
                source.generation++;
                source.state = state;
                source.plinth = source.basin.plinthState();
                source.bowls = source.basin.bowlCount();
                source.plan = FountainSprayPlan.create(basinBlock.style(), state.get(FountainBasinBlock.SIZE),
                        source.basin.layout(state).bowls());
                source.color = BiomeColors.getWaterColor(world, pos);
                source.emitter = 0;
            }
            int cadence = source.plan.emissionsPerTick();
            int count = budget.emissions(cadence, mode == ParticlesMode.DECREASED);
            for (int j = 0; j < count && remaining > 0 && DROPS.size() < budget.maxParticles()
                    && source.live < budget.maxPerFountain(); j++) {
                var emitter = source.plan.emitterForEmission(source.emitter);
                source.emitter = (source.emitter + 1) % cadence;
                boolean jet = emitter.velocityY() > 0;
                double spread = jet ? 0.06 : 0.09;
                double jitterX = (world.random.nextDouble() - 0.5) * spread;
                double jitterZ = (world.random.nextDouble() - 0.5) * spread;
                // Widen rim streams along the lip, never inward through the stone bowl.
                if (!jet && emitter.x() != 0) {
                    jitterX = Math.copySign(world.random.nextDouble() * 0.01, emitter.x());
                }
                if (!jet && emitter.z() != 0) {
                    jitterZ = Math.copySign(world.random.nextDouble() * 0.01, emitter.z());
                }
                double x = emitter.x() + jitterX, z = emitter.z() + jitterZ;
                if (!emitter.landing().contains(x, z)) continue;
                double velocityY = emitter.velocityY() * (0.88 + world.random.nextDouble() * 0.24);
                int flight = FountainSprayPlan.flightTicks(emitter.y() - emitter.landing().y(), velocityY);
                // Spread the crown and let rim streams arc outwards. Constrain the
                // landing point analytically, without collision or world searches.
                double driftX = jet ? (world.random.nextDouble()-.5)*.65 : emitter.x()*.09;
                double driftZ = jet ? (world.random.nextDouble()-.5)*.65 : emitter.z()*.09;
                for (int attempt=0; attempt<5 && !emitter.landing().contains(x+driftX,z+driftZ); attempt++) {
                    driftX *= .5; driftZ *= .5;
                }
                if (!emitter.landing().contains(x+driftX,z+driftZ)) { driftX=0; driftZ=0; }
                var particle = new FountainDropParticle(world, sprites,
                        pos.getX() + 0.5 + x, pos.getY() + emitter.y(), pos.getZ() + 0.5 + z,
                        driftX / flight, velocityY, driftZ / flight,
                        pos.getY() + emitter.landing().y(), source.color,
                        FountainSprayPlan.dropletScale(world.random.nextFloat()));
                client.particleManager.addParticle(particle);
                DROPS.add(new Drop(particle, source, source.generation, tick));
                source.live++;
                remaining--;
            }
        }
    }

    private static void updateSounds(MinecraftClient client) {
        SOUNDS.removeIf(sound -> {
            if (!sound.isDone() && FountainSound.active(sound.basin, client) && client.getSoundManager().isPlaying(sound)) return false;
            client.getSoundManager().stop(sound);
            return true;
        });
        // Sound remains independent of Minimal particles. Only known, loaded
        // fountain sources are visited, with four fountains, two staggered voices each, and 64 checks at most.
        if (!FountainParticleOption.isSoundEnabled() || tick % 10 != 0) return;
        int checks = Math.min(SOURCES.size(), MAX_SOURCE_CHECKS);
        for (int i=0; i<checks && SOUNDS.size()<8; i++) {
            if (soundCursor >= SOURCES.size()) soundCursor=0;
            Source source = SOURCES.get(soundCursor++);
            if (!FountainSound.active(source.basin, client)) continue;
            int youngest = Integer.MAX_VALUE;
            for (FountainSound sound : SOUNDS) if (sound.basin==source.basin) youngest=Math.min(youngest,sound.age());
            // The original 2.58s sample plays for about 3s at pitch .85.
            // Start the next voice halfway through; never restart a per-voice fade.
            if (youngest < 30) continue;
            if (youngest == Integer.MAX_VALUE && audibleFountains() >= 4) continue;
            FountainSound sound = new FountainSound(source.basin);
            SOUNDS.add(sound);
            client.getSoundManager().play(sound);
        }
    }

    private static int audibleFountains() {
        int count=0;
        for (int i=0; i<SOUNDS.size(); i++) {
            boolean seen=false;
            for (int j=0; j<i; j++) if (SOUNDS.get(j).basin==SOUNDS.get(i).basin) { seen=true; break; }
            if (!seen) count++;
        }
        return count;
    }

    private static final class Source {
        final FountainBasinBlockEntity basin;
        boolean valid = true;
        BlockState state, plinth;
        int bowls, emitter, live, color, generation;
        FountainSprayPlan plan;

        Source(FountainBasinBlockEntity basin) { this.basin = basin; }

        boolean matches() {
            return valid && !basin.isRemoved() && state == basin.getCachedState()
                    && plinth == basin.plinthState() && bowls == basin.bowlCount();
        }
    }

    private record Drop(FountainDropParticle particle, Source source, int generation, long born) { }
}
