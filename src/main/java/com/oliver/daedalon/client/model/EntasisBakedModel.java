package com.oliver.daedalon.client.model;

import com.oliver.daedalon.Daedalon;
import com.oliver.daedalon.block.EntasisColumnBlock;
import com.oliver.daedalon.block.EntasisProfile;
import com.oliver.daedalon.client.model.obj.DecorSurfaceLighting;
import com.oliver.daedalon.client.model.obj.ObjMeshModelLoadingPlugin;
import com.oliver.daedalon.client.model.obj.ShaderTerrainNormalBridge;
import com.oliver.daedalon.registry.DecorMaterial;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.mesh.Mesh;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.json.ModelOverrideList;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Supplier;

public final class EntasisBakedModel implements BakedModel, FabricBakedModel {
    private static final int ITEM_SLICE = EntasisProfile.slice(1, 0);
    private static final int VARIANTS = 2 * (EntasisProfile.MAX_SLICE + 1);
    private static final int NORMAL_TAG = ShaderTerrainNormalBridge.encodeObjTag(0);
    private static final int REPEAT = 6;
    private static final int SHEET_COLUMNS = 2 * REPEAT;
    private static final int WHITE = 0xFFFFFFFF;

    private final BakedModel metadata;
    private final ModelCache cache;

    private EntasisBakedModel(BakedModel metadata, ModelCache cache) {
        this.metadata = metadata;
        this.cache = cache;
    }

    public static void register() {
        ModelLoadingPlugin.register(plugin -> {
            var variants = new AtomicReferenceArray<Variant>(VARIANTS);
            var textures = new HashMap<String, SpriteIdentifier>();
            var caches = new HashMap<SpriteIdentifier, ModelCache>();
            for (DecorMaterial material : DecorMaterial.values()) {
                addTexture(textures, material.id(), false);
                addTexture(textures, material.id(), true);
            }
            plugin.modifyModelAfterBake().register((model, context) -> {
                ModelIdentifier id = context.topLevelId();
                if (id == null || !id.id().getNamespace().equals(Daedalon.MOD_ID)) return model;
                SpriteIdentifier texture = textures.get(id.id().getPath());
                if (texture == null) return model;
                var cache = caches.computeIfAbsent(texture, sprite -> new ModelCache(context.textureGetter().apply(sprite), variants));
                return new EntasisBakedModel(model, cache);
            });
        });
    }

    private static void addTexture(Map<String, SpriteIdentifier> textures, String material, boolean aged) {
        String finish = aged ? "_aged" : "";
        String path = material + finish + "_entasis_column";
        if (!(Registries.BLOCK.get(Identifier.of(Daedalon.MOD_ID, path)) instanceof EntasisColumnBlock)) return;
        var texture = Identifier.of(Daedalon.MOD_ID, "block/" + ObjMeshModelLoadingPlugin.SPARTAN_BLOCK_PREFIX + material + finish);
        textures.put(path, new SpriteIdentifier(PlayerScreenHandler.BLOCK_ATLAS_TEXTURE, texture));
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitBlockQuads(BlockRenderView world, BlockState state, BlockPos pos, Supplier<Random> random,
                               RenderContext context) {
        Variant variant = cache.variant(state.get(EntasisColumnBlock.SLICE), state.get(EntasisColumnBlock.BASE));
        if (world == null) {
            cache.emit(variant, 0, 0, context);
            return;
        }
        int column = Math.floorMod(pos.getX() + pos.getZ(), REPEAT);
        int row = Math.floorMod(-pos.getY(), REPEAT);
        try (var lighting = DecorSurfaceLighting.acquirePreservingBlockLight(world, pos)) {
            context.pushTransform(lighting);
            try {
                cache.emit(variant, column, row, context);
            } finally {
                context.popTransform();
            }
        }
    }

    @Override
    public void emitItemQuads(ItemStack stack, Supplier<Random> random, RenderContext context) {
        cache.emit(cache.variant(ITEM_SLICE, true), 0, 0, context);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction face, Random random) {
        if (face != null) return List.of();
        return state == null ? cache.vanilla(ITEM_SLICE, true)
                : cache.vanilla(state.get(EntasisColumnBlock.SLICE), state.get(EntasisColumnBlock.BASE));
    }

    @Override public boolean useAmbientOcclusion() { return false; }
    @Override public boolean hasDepth() { return true; }
    @Override public boolean isSideLit() { return metadata.isSideLit(); }
    @Override public boolean isBuiltin() { return false; }
    @Override public Sprite getParticleSprite() { return metadata.getParticleSprite(); }
    @Override public ModelTransformation getTransformation() { return metadata.getTransformation(); }
    @Override public ModelOverrideList getOverrides() { return metadata.getOverrides(); }

    /** Shares geometry across materials and binds the atlas sprite for each finish. */
    private static final class ModelCache {
        private final Sprite sprite;
        private final AtomicReferenceArray<Variant> variants;
        private final AtomicReferenceArray<List<BakedQuad>> vanilla = new AtomicReferenceArray<>(VARIANTS);
        private final RenderContext.QuadTransform[][] textures = new RenderContext.QuadTransform[REPEAT][REPEAT];

        private ModelCache(Sprite sprite, AtomicReferenceArray<Variant> variants) {
            this.sprite = sprite;
            this.variants = variants;
            float minU = sprite.getMinU();
            float minV = sprite.getMinV();
            float uScale = (sprite.getMaxU() - minU) / SHEET_COLUMNS;
            float vScale = (sprite.getMaxV() - minV) / REPEAT;
            for (int column = 0; column < REPEAT; column++) {
                for (int row = 0; row < REPEAT; row++) {
                    float uOffset = column;
                    float vOffset = row;
                    textures[column][row] = quad -> {
                        for (int vertex = 0; vertex < 4; vertex++) {
                            quad.uv(vertex, minU + (uOffset + quad.u(vertex)) * uScale,
                                    minV + (vOffset + quad.v(vertex)) * vScale);
                        }
                        return true;
                    };
                }
            }
        }

        private Variant variant(int slice, boolean base) {
            int index = variantIndex(slice, base);
            Variant variant = variants.get(index);
            if (variant == null) {
                var created = new Variant(EntasisGeometry.build(slice, base));
                variant = variants.compareAndExchange(index, null, created);
                if (variant == null) variant = created;
            }
            return variant;
        }

        private List<BakedQuad> vanilla(int slice, boolean base) {
            int index = variantIndex(slice, base);
            List<BakedQuad> value = vanilla.get(index);
            if (value == null) {
                var created = variant(slice, base).bakeVanilla(sprite);
                value = vanilla.compareAndExchange(index, null, created);
                if (value == null) value = created;
            }
            return value;
        }

        private static int variantIndex(int slice, boolean base) {
            return slice * 2 + (base ? 1 : 0);
        }

        private void emit(Variant variant, int column, int row, RenderContext context) {
            context.pushTransform(textures[column][row]);
            try {
                variant.mesh().outputTo(context.getEmitter());
            } finally {
                context.popTransform();
            }
        }
    }

    private static float atlasU(Sprite sprite, float u) {
        return sprite.getMinU() + u * ((sprite.getMaxU() - sprite.getMinU()) / SHEET_COLUMNS);
    }

    private static float atlasV(Sprite sprite, float v) {
        return sprite.getMinV() + v * ((sprite.getMaxV() - sprite.getMinV()) / REPEAT);
    }

    private static final class Variant {
        private final List<EntasisGeometry.Face> geometry;
        private volatile Mesh mesh;

        private Variant(List<EntasisGeometry.Face> geometry) {
            this.geometry = geometry;
        }

        private Mesh mesh() {
            Mesh value = mesh;
            return value == null ? prepareMesh() : value;
        }

        private synchronized Mesh prepareMesh() {
            if (mesh != null) return mesh;
            var builder = RendererAccess.INSTANCE.getRenderer().meshBuilder();
            QuadEmitter quad = builder.getEmitter();
            for (var face : geometry) {
                quad.nominalFace(face.direction()).tag(NORMAL_TAG);
                emitVertex(quad, 0, face.a());
                emitVertex(quad, 1, face.b());
                emitVertex(quad, 2, face.c());
                emitVertex(quad, 3, face.d());
                quad.emit();
            }
            mesh = builder.build();
            return mesh;
        }

        private List<BakedQuad> bakeVanilla(Sprite sprite) {
            var result = new ArrayList<BakedQuad>(geometry.size());
            for (var face : geometry) {
                int[] vertices = new int[32];
                writeVanilla(vertices, 0, face.a(), sprite);
                writeVanilla(vertices, 8, face.b(), sprite);
                writeVanilla(vertices, 16, face.c(), sprite);
                writeVanilla(vertices, 24, face.d(), sprite);
                result.add(new BakedQuad(vertices, -1, face.direction(), sprite, true));
            }
            return List.copyOf(result);
        }

        private static void emitVertex(QuadEmitter quad, int index, EntasisGeometry.Vertex vertex) {
            quad.pos(index, vertex.x(), vertex.y(), vertex.z());
            quad.normal(index, vertex.nx(), vertex.ny(), vertex.nz());
            quad.color(index, WHITE);
            quad.uv(index, vertex.u(), vertex.v());
        }

        private static void writeVanilla(int[] data, int offset, EntasisGeometry.Vertex vertex, Sprite sprite) {
            data[offset] = Float.floatToRawIntBits(vertex.x());
            data[offset + 1] = Float.floatToRawIntBits(vertex.y());
            data[offset + 2] = Float.floatToRawIntBits(vertex.z());
            data[offset + 3] = WHITE;
            data[offset + 4] = Float.floatToRawIntBits(atlasU(sprite, vertex.u()));
            data[offset + 5] = Float.floatToRawIntBits(atlasV(sprite, vertex.v()));
            data[offset + 7] = signedNormal(vertex.nx()) | signedNormal(vertex.ny()) << 8 | signedNormal(vertex.nz()) << 16;
        }

        private static int signedNormal(float component) {
            return Math.round(component * 127) & 0xFF;
        }
    }
}
