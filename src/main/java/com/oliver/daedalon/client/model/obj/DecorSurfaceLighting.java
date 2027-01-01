package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.LanternBlock;
import com.oliver.daedalon.block.MonopterosBlock;
import com.oliver.daedalon.client.model.obj.MonopterosSurfaceLighting.Side;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;

import java.util.Arrays;
import java.util.function.ToIntBiFunction;

/** Samples block and sky light at the final positions of placed decorative geometry. */
public final class DecorSurfaceLighting implements RenderContext.QuadTransform, AutoCloseable {
    private static final ThreadLocal<DecorSurfaceLighting> THREAD_CACHE =
            ThreadLocal.withInitial(DecorSurfaceLighting::new);
    private static final ThreadLocal<int[]> SAMPLED_BLOCK_CHANNEL = ThreadLocal.withInitial(() -> new int[4]);
    // All current sizes fit this cache, including an 8m roof and a stacked fountain.
    private static final int CACHE_RADIUS = 8;
    private static final int CACHE_DIAMETER = 2 * CACHE_RADIUS;
    private static final int CACHE_VOLUME = CACHE_DIAMETER * CACHE_DIAMETER * CACHE_DIAMETER;
    private static final int OPAQUE_CONTACT = 1 << 8;
    private static final int SAMPLE_BITS = 9; // packed block and sky levels, plus the contact flag
    private static final int NO_BLOCK_SAMPLE = 1 << 8;

    private final int[] samples = new int[CACHE_VOLUME];
    private final BlockPos.Mutable cursor = new BlockPos.Mutable();
    private final RenderContext.QuadTransform raisedBaseFoot = this::seedRaisedBaseFootSky;
    private DecorSurfaceLighting nested;
    private BlockRenderView world;
    private MonopterosBlock.Diameter dome;
    private boolean preserveBlockLight;
    private int lanternLevel;
    private LanternExteriorLight exterior;
    private boolean exteriorReady;
    private ToIntBiFunction<LightType, BlockPos> readLight;
    private int originX, originY, originZ;
    private int stamp;

    private DecorSurfaceLighting() {}

    DecorSurfaceLighting(ToIntBiFunction<LightType, BlockPos> readLight, BlockPos origin) {
        this(readLight, origin, false);
    }

    DecorSurfaceLighting(ToIntBiFunction<LightType, BlockPos> readLight, BlockPos origin, boolean preserveBlockLight) {
        this.readLight = readLight;
        start(origin, preserveBlockLight, 0);
    }

    DecorSurfaceLighting(ToIntBiFunction<LightType, BlockPos> readLight, BlockPos origin, int lanternLevel) {
        this.readLight = readLight;
        start(origin, false, lanternLevel);
    }

    public static DecorSurfaceLighting acquire(BlockRenderView world, BlockPos pos) {
        DecorSurfaceLighting lighting = THREAD_CACHE.get();
        while (lighting.world != null) {
            if (lighting.nested == null) lighting.nested = new DecorSurfaceLighting();
            lighting = lighting.nested;
        }
        var state = world.getBlockState(pos);
        lighting.world = world;
        lighting.dome = state.getBlock() instanceof MonopterosBlock ? state.get(MonopterosBlock.DIAMETER) : null;
        // Domes separate their two sides. Lanterns separately reconstruct the light outside the flame.
        int level = state.getBlock() instanceof LanternBlock ? LanternBlock.lightLevel(state) : 0;
        lighting.start(pos, lighting.dome == null && level == 0, level);
        return lighting;
    }

    public static void emit(BlockRenderView world, BlockPos pos, RenderContext context, Runnable draw) {
        if (world == null) {
            draw.run();
            return;
        }
        try (var lighting = acquire(world, pos)) {
            context.pushTransform(lighting);
            try {
                draw.run();
            } finally {
                context.popTransform();
            }
        }
    }

    private void start(BlockPos origin, boolean preserveBlockLight, int lanternLevel) {
        this.preserveBlockLight = preserveBlockLight;
        this.lanternLevel = lanternLevel;
        exteriorReady = false;
        originX = origin.getX();
        originY = origin.getY();
        originZ = origin.getZ();
        // Stamps let each draw reuse the array without clearing it or keeping old world light.
        if (++stamp == (1 << (Integer.SIZE - SAMPLE_BITS))) {
            Arrays.fill(samples, 0);
            stamp = 1;
        }
    }

    @Override
    public void close() {
        world = null;
        dome = null;
        preserveBlockLight = false;
        lanternLevel = 0;
    }

    @Override
    public boolean transform(MutableQuadView quad) {
        if (quad.material().emissive()) return true;
        var outside = lanternLevel > 0 && ShaderTerrainNormalBridge.isLanternExterior(quad.tag())
                ? lanternExterior() : null;
        Side side = Side.ALL;
        boolean solid = ShaderTerrainNormalBridge.isSolidObjQuad(quad.tag());
        boolean directional = preserveBlockLight && solid;
        if (outside != null || directional || (dome != null && solid)) {
            if (dome != null) side = MonopterosSurfaceLighting.surface(dome, quad);
            quad.tag(ShaderTerrainNormalBridge.markSampledBlockLightObjQuad(quad.tag()));
        }
        float lastX = Float.NaN, lastY = Float.NaN, lastZ = Float.NaN;
        float lastNx = 0, lastNy = 0, lastNz = 0;
        int local = 0;
        for (int vertex = 0; vertex < 4; vertex++) {
            float x = quad.x(vertex), y = quad.y(vertex), z = quad.z(vertex);
            boolean oriented = directional && quad.hasNormal(vertex);
            float nx = oriented ? quad.normalX(vertex) : 0;
            float ny = oriented ? quad.normalY(vertex) : 0;
            float nz = oriented ? quad.normalZ(vertex) : 0;
            // Fabric repeats the last corner of a triangle. A hard edge can also repeat a
            // position with a different normal, which must keep its own light sample.
            if (x != lastX || y != lastY || z != lastZ || nx != lastNx || ny != lastNy || nz != lastNz) {
                if (oriented) local = surfaceLightAt(x, y, z, nx, ny, nz);
                else if (side != Side.ALL) local = domeLightAt(dome, side, x, y, z);
                else if (outside != null) local = lightAt(null, side, x, y, z, outside);
                else local = lightAt(x, y, z);
                lastX = x;
                lastY = y;
                lastZ = z;
                lastNx = nx;
                lastNy = ny;
                lastNz = nz;
            }
            quad.lightmap(vertex, brighter(quad.lightmap(vertex), local));
        }
        return true;
    }

    private LanternExteriorLight lanternExterior() {
        if (!exteriorReady) {
            // Previews and incomplete light snapshots may not include this source at all.
            if ((sample(0, 0, 0) & 15) < lanternLevel) {
                lanternLevel = 0;
                return null;
            }
            if (exterior == null) exterior = new LanternExteriorLight(this::sample, this::neighbourEmission);
            exterior.rebuild(lanternLevel);
            exteriorReady = true;
        }
        return exterior;
    }

    private int neighbourEmission(int x, int y, int z) {
        if (world == null) return 0;
        return world.getBlockState(cursor.set(originX + x, originY + y, originZ + z)).getLuminance();
    }

    void emitRaisedBase(Mesh base, RenderContext context) {
        context.pushTransform(raisedBaseFoot);
        try {
            base.outputTo(context.getEmitter());
        } finally {
            context.popTransform();
        }
    }

    private boolean seedRaisedBaseFootSky(MutableQuadView quad) {
        var face = quad.nominalFace();
        if (face == null || !face.getAxis().isHorizontal() || quad.material().emissive()) return true;

        for (int v = 0; v < 4; v++) {
            if (quad.y(v) != 0.0F) continue;
            float x = quad.x(v) - .5F, z = quad.z(v) - .5F;
            int x0 = MathHelper.floor(x), z0 = MathHelper.floor(z);
            float fx = x - x0, fz = z - z0;
            float sky = 0;
            boolean corrected = false;
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) {
                    float weight = (dx == 0 ? 1 - fx : fx) * (dz == 0 ? 1 - fz : fz);
                    if (weight == 0) continue;
                    int sx = x0 + dx, sz = z0 + dz;
                    int lower = sample(sx, -1, sz) >>> 4;
                    int upper = sample(sx, 0, sz) >>> 4;
                    // Only fix the exposed-floor discontinuity. Keep attenuated sky
                    // and the original samples through openings/non-full supports.
                    if (lower == 0 && upper == 15) {
                        cursor.set(originX + sx, originY - 1, originZ + sz);
                        var floor = world.getBlockState(cursor);
                        if (floor.getFluidState().isEmpty() && floor.isOpaqueFullCube(world, cursor)) {
                            lower = upper;
                            corrected = true;
                        }
                    }
                    sky += (lower + upper) * weight;
                }
            }
            // At y=0 each layer has weight 1/2. Encode sky only; leave block light alone.
            if (corrected) {
                quad.lightmap(v, brighter(quad.lightmap(v), Math.round(sky * 8) << 16));
            }
        }
        return true;
    }

    /** Returns -1 if any cell used by interpolation has different light. */
    public int uniformLight(Box localBounds) {
        int minX = MathHelper.floor(localBounds.minX - .5), maxX = MathHelper.ceil(localBounds.maxX - .5);
        int minY = MathHelper.floor(localBounds.minY - .5), maxY = MathHelper.ceil(localBounds.maxY - .5);
        int minZ = MathHelper.floor(localBounds.minZ - .5), maxZ = MathHelper.ceil(localBounds.maxZ - .5);
        int first = sample(minX, minY, minZ);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (sample(x, y, z) != first) return -1;
                }
            }
        }
        return ((first & 15) << 4) | ((first >> 4) << 20);
    }

    public static int brighter(int nativeLight, int localLight) {
        return Math.max(nativeLight & 0xFFFF, localLight & 0xFFFF)
                | Math.max(nativeLight & 0xFFFF0000, localLight & 0xFFFF0000);
    }

    /** Animated parts bypass the terrain lighting hooks. Keep native sky and the local block gradient. */
    public static int withLocalBlockLight(int nativeLight, int localLight) {
        return brighter(nativeLight & 0xFFFF0000, localLight);
    }

    /** Sample the incident side of a surface, just as a full cube uses the adjoining cell.
     * Keep sky at the vertex. A jump larger than one light level over half a block indicates
     * an obstruction, so a nearby wall cannot turn a lit edge black or leak a distant lamp. */
    public int surfaceLightAt(float x, float y, float z, float nx, float ny, float nz) {
        int local = lightAt(x, y, z);
        int outside = lightAt(x + .5f * nx, y + .5f * ny, z + .5f * nz);
        return local + MathHelper.clamp((outside & 255) - (local & 255), -16, 16);
    }

    public static void saveBlockChannel(MutableQuadView quad) {
        if (!ShaderTerrainNormalBridge.preservesBlockLight(quad.tag())) return;
        int[] channels = SAMPLED_BLOCK_CHANNEL.get();
        for (int i = 0; i < 4; i++) channels[i] = quad.lightmap(i) & 0xFFFF;
    }

    public static void restoreBlockChannel(MutableQuadView quad) {
        if (!ShaderTerrainNormalBridge.preservesBlockLight(quad.tag())) return;
        int[] channels = SAMPLED_BLOCK_CHANNEL.get();
        for (int i = 0; i < 4; i++) quad.lightmap(i, (quad.lightmap(i) & 0xFFFF0000) | channels[i]);
    }

    public int lightAt(float x, float y, float z) {
        return lightAt(null, Side.ALL, x, y, z, null);
    }

    int domeLightAt(MonopterosBlock.Diameter diameter, Side side, float x, float y, float z) {
        int light = lightAt(diameter, side, x, y, z, null);
        if ((light & NO_BLOCK_SAMPLE) == 0) return light;
        // A few underside vertices in the steepest part of the dome have no
        // interior corner in their immediate lattice. Sample towards the cavity.
        int inside = side == Side.INSIDE
                ? lightAt(diameter, side, stepToCentre(x), y - 1, stepToCentre(z), null) : 0;
        return (light & 0xFFFF0000) | (inside & 0xFF);
    }

    private static float stepToCentre(float value) {
        return value < .5f ? Math.min(.5f, value + 1) : Math.max(.5f, value - 1);
    }

    private int lightAt(MonopterosBlock.Diameter diameter, Side side, float x, float y, float z,
                        LanternExteriorLight outside) {
        // Light values are located at block centers. Interpolate each channel separately.
        x -= .5F;
        y -= .5F;
        z -= .5F;
        int cellX = MathHelper.floor(x), cellY = MathHelper.floor(y), cellZ = MathHelper.floor(z);
        float fx = x - cellX, fy = y - cellY, fz = z - cellZ;
        float block = 0, sky = 0, sideWeight = 0, exteriorSky = 0;
        for (int dx = 0; dx <= 1; dx++) {
            float xWeight = dx == 0 ? 1 - fx : fx;
            if (xWeight == 0) continue;
            for (int dy = 0; dy <= 1; dy++) {
                float xyWeight = xWeight * (dy == 0 ? 1 - fy : fy);
                if (xyWeight == 0) continue;
                for (int dz = 0; dz <= 1; dz++) {
                    float weight = xyWeight * (dz == 0 ? 1 - fz : fz);
                    if (weight == 0) continue;
                    int light = outside == null ? corner(cellX + dx, cellY + dy, cellZ + dz)
                            : outside.sample(cellX + dx, cellY + dy, cellZ + dz);
                    float weightedSky = ((light >> 4) & 15) * weight;
                    sky += weightedSky;
                    // At a wall or floor, half of a surface's interpolation cells can be
                    // inside solid stone. Keep genuinely dark air in the interpolation.
                    if ((light & OPAQUE_CONTACT) != 0) continue;
                    if (side == Side.ALL || (side == Side.INSIDE) == MonopterosSurfaceLighting.insideSample(
                            diameter, cellX + dx, cellY + dy, cellZ + dz)) {
                        block += (light & 15) * weight;
                        sideWeight += weight;
                        if (side == Side.OUTSIDE) exteriorSky += weightedSky;
                    }
                }
            }
        }
        // The roof blocks skylight too. Exclude the darker cavity from the exposed stone,
        // retaining the ordinary sky gradient under the eave and when no outside sample exists.
        if (side == Side.OUTSIDE && sideWeight > 0) sky = exteriorSky / sideWeight;
        int blockChannel = sideWeight > 0 ? Math.round(block * 16 / sideWeight)
                : side == Side.ALL ? 0 : NO_BLOCK_SAMPLE;
        return blockChannel | (Math.round(sky * 16) << 16);
    }

    private int sample(int x, int y, int z) {
        return corner(x, y, z) & 255;
    }

    private int corner(int x, int y, int z) {
        int cx = x + CACHE_RADIUS, cy = y + CACHE_RADIUS, cz = z + CACHE_RADIUS;
        if ((cx | cy | cz) < 0 || (cx | cy | cz) >= CACHE_DIAMETER) return readCell(x, y, z);
        int index = (cy * CACHE_DIAMETER + cx) * CACHE_DIAMETER + cz;
        int entry = samples[index];
        if (entry >>> SAMPLE_BITS == stamp) return entry & ((1 << SAMPLE_BITS) - 1);
        int light = readCell(x, y, z);
        samples[index] = (stamp << SAMPLE_BITS) | light;
        return light;
    }

    private int readCell(int x, int y, int z) {
        cursor.set(originX + x, originY + y, originZ + z);
        if (world != null) {
            int packed = world instanceof DecorLightView snapshot ? snapshot.daedalon$packedLight(cursor) : -1;
            if (packed < 0) {
                packed = world.getLightLevel(LightType.BLOCK, cursor) | (world.getLightLevel(LightType.SKY, cursor) << 4);
            }
            if (preserveBlockLight && (packed & 15) == 0) {
                var state = world.getBlockState(cursor);
                if (state.getLuminance() == 0 && state.getFluidState().isEmpty() && state.isOpaqueFullCube(world, cursor)) {
                    packed |= OPAQUE_CONTACT;
                }
            }
            return packed;
        }
        return readLight.applyAsInt(LightType.BLOCK, cursor) | (readLight.applyAsInt(LightType.SKY, cursor) << 4);
    }
}
