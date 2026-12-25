package com.oliver.daedalon.client.glaux.model;

import com.oliver.daedalon.client.model.obj.DecorSurfaceLighting;
import com.oliver.daedalon.client.model.obj.GlauxObjBridge;
import com.oliver.daedalon.client.model.obj.MonopterosRenderBounds;
import com.oliver.daedalon.glaux.GlauxBlock;
import com.oliver.daedalon.glaux.GlauxShape;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.Baker;
import net.minecraft.client.render.model.ModelBakeSettings;
import net.minecraft.client.render.model.UnbakedModel;
import net.minecraft.client.render.model.json.ModelOverrideList;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.SpriteIdentifier;
import net.minecraft.client.util.ModelIdentifier;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Function;
import java.util.function.Supplier;

public final class GlauxModelLoadingPlugin {
    private static final Identifier DISPLAY=new Identifier("daedalon","block/mesh/glaux_display");
    private static final Identifier UPPER_BODY = new Identifier("daedalon", "block/glaux/glaux_body_upper");
    private GlauxModelLoadingPlugin() { }
    public static void register() {
        PreparableModelLoadingPlugin.register((manager,executor)->CompletableFuture.supplyAsync(()->{try{return GlauxObjBridge.prepare(manager);}catch(Exception e){throw new CompletionException(e);}},executor),(prepared,context)->{
            context.resolveModel().register(request->{String path=request.id().getPath();if(!request.id().getNamespace().equals("daedalon"))return null;
                if(path.equals("glaux")&&(!(request.id() instanceof ModelIdentifier id)||!id.getVariant().equals("inventory")))return null;
                String kind=switch(path){case "block/glaux/glaux_body_lower"->"body_lower";case "block/glaux/glaux_body_upper"->"body_upper";case "item/glaux","glaux"->"item";default->null;};
                return kind==null?null:new Model(prepared,kind);
            });
        });
    }
    private record Model(GlauxObjBridge.Prepared prepared,String kind) implements UnbakedModel {
        @Override public Collection<Identifier> getModelDependencies(){return kind.equals("body_lower") ? List.of(DISPLAY, UPPER_BODY) : List.of(DISPLAY);}
        @Override public void setParents(Function<Identifier,UnbakedModel> loader) { }
        @Override public BakedModel bake(Baker baker,Function<SpriteIdentifier,Sprite> getter,ModelBakeSettings settings,Identifier modelId) {
            BakedModel metadata=baker.bake(DISPLAY,settings);
            GlauxHeadMeshes.current=prepared.heads(getter);
            BakedModel baked=prepared.staticModel(kind,metadata,getter,modelId);
            if (kind.equals("item")) return baked;
            BakedModel upper = kind.equals("body_lower") ? baker.bake(UPPER_BODY, settings) : null;
            return new Facing(baked, upper);
        }
    }
    private static final class Facing implements BakedModel,FabricBakedModel {
        private final BakedModel delegate;
        private final BakedModel upper;
        private static final RenderContext.QuadTransform RAISE = quad -> {
            for (int i = 0; i < 4; i++) quad.pos(i, quad.x(i), quad.y(i) + 1, quad.z(i));
            return true;
        };
        private Facing(BakedModel delegate, BakedModel upper) {
            this.delegate = delegate;
            this.upper = upper;
        }
        @Override public boolean isVanillaAdapter(){return false;}
        @Override public void emitBlockQuads(BlockRenderView world,BlockState state,BlockPos pos,Supplier<Random> random,RenderContext context){
            BlockPos upperPos = upper != null && world != null ? pos.up() : null;
            BlockState upperState = state.get(GlauxBlock.HALF) == DoubleBlockHalf.LOWER
                    ? state.with(GlauxBlock.HALF, DoubleBlockHalf.UPPER) : state;
            boolean sharedCell = upperPos != null && world.getBlockState(upperPos) != upperState;
            MonopterosRenderBounds.mark(pos, sharedCell ? GlauxShape.bounds(state.get(GlauxBlock.FACING))
                    : state.getOutlineShape(world, pos).getBoundingBox());
            emitBody(world, state, pos, random, context);
            if (sharedCell) {
                context.pushTransform(RAISE);
                try {
                    if (upper instanceof Facing body) body.emitBody(world, upperState, upperPos, random, context);
                    else ((FabricBakedModel) upper).emitBlockQuads(world, upperState, upperPos, random, context);
                } finally {
                    context.popTransform();
                }
            }
        }
        private void emitBody(BlockRenderView world, BlockState state, BlockPos pos, Supplier<Random> random,
                              RenderContext context) {
            DecorSurfaceLighting.emit(world, pos, context, () -> {
                context.pushTransform(Turn.CACHE[state.get(GlauxBlock.FACING).getHorizontal()]);
                try {
                    ((FabricBakedModel) delegate).emitBlockQuads(world, state, pos, random, context);
                } finally {
                    context.popTransform();
                }
            });
        }
        @Override public void emitItemQuads(ItemStack stack,Supplier<Random> random,RenderContext context){((FabricBakedModel)delegate).emitItemQuads(stack,random,context);}
        @Override public List<BakedQuad> getQuads(BlockState state,Direction face,Random random){return delegate.getQuads(state,face,random);}
        @Override public boolean useAmbientOcclusion(){return delegate.useAmbientOcclusion();}
        @Override public boolean hasDepth(){return delegate.hasDepth();}
        @Override public boolean isSideLit(){return delegate.isSideLit();}
        @Override public boolean isBuiltin(){return delegate.isBuiltin();}
        @Override public Sprite getParticleSprite(){return delegate.getParticleSprite();}
        @Override public ModelTransformation getTransformation(){return delegate.getTransformation();}
        @Override public ModelOverrideList getOverrides(){return delegate.getOverrides();}
    }
    private static final class Turn implements RenderContext.QuadTransform {
        private static final Turn[] CACHE=new Turn[4];
        static{for(Direction d:Direction.Type.HORIZONTAL)CACHE[d.getHorizontal()]=new Turn(GlauxBlock.rotationDegrees(d));}
        private final float c,s;
        private Turn(float degrees){double a=Math.toRadians(degrees);c=(float)Math.rint(Math.cos(a));s=(float)Math.rint(Math.sin(a));}
        @Override public boolean transform(MutableQuadView q){for(int v=0;v<4;v++){float x=q.x(v)-.5F,z=q.z(v)-.5F;q.pos(v,.5F+c*x+s*z,q.y(v),.5F+c*z-s*x);if(q.hasNormal(v)){float nx=q.normalX(v),nz=q.normalZ(v);q.normal(v,c*nx+s*nz,q.normalY(v),c*nz-s*nx);}}q.cullFace(null);Direction f=q.nominalFace();if(f!=null)q.nominalFace(Direction.getFacing(c*f.getOffsetX()+s*f.getOffsetZ(),f.getOffsetY(),c*f.getOffsetZ()-s*f.getOffsetX()));return true;}
    }
}
