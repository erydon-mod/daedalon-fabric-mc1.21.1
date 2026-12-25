package com.oliver.daedalon.block;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.block.BlockState;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.ChunkSection;

import java.util.Arrays;

/** Sparse, per-world lookup of decor extending outside its own cell. Keys always belong to loaded owners. */
public final class FinialRaycast {
    private static final long[] EMPTY = {};
    private FinialRaycast() {}

    public static final class Index {
        final Long2ObjectOpenHashMap<long[]> cells = new Long2ObjectOpenHashMap<>();
        final Long2ObjectOpenHashMap<long[]> owners = new Long2ObjectOpenHashMap<>();
        final Long2ObjectOpenHashMap<LongOpenHashSet> chunks = new Long2ObjectOpenHashMap<>();
    }

    public interface IndexedWorld {
        Index daedalon$index(boolean create);
        void daedalon$clearIndex();
    }

    private static Index index(BlockView world,boolean create) {
        return world instanceof IndexedWorld indexed ? indexed.daedalon$index(create) : null;
    }

    public interface Section {
        void daedalon$locate(World world, int x, int y, int z);
    }

    public static void registerServer() {
        ServerChunkEvents.CHUNK_LOAD.register(FinialRaycast::loadChunk);
        ServerChunkEvents.CHUNK_UNLOAD.register(FinialRaycast::unloadChunk);
        ServerWorldEvents.UNLOAD.register((server,world) -> clearWorld(world));
    }

    public static void loadChunk(World world, WorldChunk chunk) {
        int x = chunk.getPos().getStartX(), z = chunk.getPos().getStartZ();
        forgetChunk(world, x >> 4, z >> 4);
        var sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length; i++) {
            var section = sections[i];
            if (section == null) continue;
            int y = world.getBottomY() + (i << 4);
            ((Section)section).daedalon$locate(world,x,y,z);
            loadSection(world,x,y,z,section);
        }
    }

    public static void loadSection(World world,int x0,int y0,int z0,ChunkSection section) {
        if (!section.hasAny(DecorOverhangs::candidate)) return;
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            BlockState state = section.getBlockState(x,y,z);
            if (DecorOverhangs.candidate(state)) update(world,new BlockPos(x0+x,y0+y,z0+z),state);
        }
    }

    public static void unloadChunk(World world,WorldChunk chunk) {
        for (var section:chunk.getSectionArray())
            if (section!=null) ((Section)section).daedalon$locate(null,0,0,0);
        forgetChunk(world,chunk.getPos().x,chunk.getPos().z);
    }

    public static void replaceSection(World world,int x,int y,int z,ChunkSection section) {
        var index=index(world,false);
        if (index!=null) synchronized (index) {
            var inChunk=index.chunks.get(ChunkPos.toLong(x>>4,z>>4));
            if (inChunk!=null) for (long key:inChunk.toLongArray()) {
                if ((BlockPos.unpackLongY(key)>>4)==(y>>4)) remove(index,key);
            }
        }
        loadSection(world,x,y,z,section);
    }

    public static void update(BlockView world, BlockPos owner, BlockState state) {
        Box bounds = DecorOverhangs.candidate(state) ? DecorOverhangs.bounds(state) : null;
        var index = index(world,bounds!=null);
        if (index == null) return;
        long key = owner.asLong();
        synchronized (index) {
            remove(index,key);
            if (bounds == null) return;
            var touched = new LongArrayList();
            for (int y=(int)Math.floor(bounds.minY); y<(int)Math.ceil(bounds.maxY); y++)
                for (int x=(int)Math.floor(bounds.minX); x<(int)Math.ceil(bounds.maxX); x++)
                    for (int z=(int)Math.floor(bounds.minZ); z<(int)Math.ceil(bounds.maxZ); z++) {
                        if (x==0 && y==0 && z==0) continue;
                        long cell=BlockPos.asLong(owner.getX()+x,owner.getY()+y,owner.getZ()+z);
                        var previous=index.cells.get(cell);
                        var next=previous==null ? new long[1] : Arrays.copyOf(previous,previous.length+1);
                        next[next.length-1]=key;
                        Arrays.sort(next); // Deterministic ties, independent of placement order.
                        index.cells.put(cell,next);
                        touched.add(cell);
                    }
            if (touched.isEmpty()) return;
            index.owners.put(key,touched.toLongArray());
            index.chunks.computeIfAbsent(ChunkPos.toLong(owner.getX()>>4,owner.getZ()>>4), ignored -> new LongOpenHashSet()).add(key);
        }
    }

    private static void remove(Index index,long key) {
        var touched=index.owners.remove(key);
        if (touched==null) return;
        long chunk=ChunkPos.toLong(BlockPos.unpackLongX(key)>>4,BlockPos.unpackLongZ(key)>>4);
        var inChunk=index.chunks.get(chunk);
        inChunk.remove(key);
        if (inChunk.isEmpty()) index.chunks.remove(chunk);
        for (long cell:touched) {
            var old=index.cells.get(cell);
            if (old.length==1) index.cells.remove(cell);
            else {
                int i=Arrays.binarySearch(old,key);
                var next=Arrays.copyOf(old,old.length-1);
                System.arraycopy(old,i+1,next,i,old.length-i-1);
                index.cells.put(cell,next);
            }
        }
    }

    public static void forgetChunk(BlockView world,int x,int z) {
        var index=index(world,false);
        if (index==null) return;
        synchronized (index) {
            var inChunk=index.chunks.get(ChunkPos.toLong(x,z));
            if (inChunk!=null) for (long key:inChunk.toLongArray()) remove(index,key);
        }
    }

    public static void clearWorld(BlockView world) {
        if (world instanceof IndexedWorld indexed) indexed.daedalon$clearIndex();
    }

    static long[] owners(BlockView world,long cell) {
        var index=index(world,false);
        if (index==null) return EMPTY;
        synchronized (index) { return index.cells.getOrDefault(cell,EMPTY); }
    }

    public static boolean active(BlockView world) {
        var index=index(world,false);
        if (index==null) return false;
        synchronized (index) { return !index.cells.isEmpty(); }
    }

    record Cell(long pos,long[] owners) {}

    static java.util.List<Cell> intersecting(BlockView world,Box box) {
        var index=index(world,false);
        if (index==null) return java.util.List.of();
        int x0=(int)Math.floor(box.minX), y0=(int)Math.floor(box.minY), z0=(int)Math.floor(box.minZ);
        int x1=(int)Math.ceil(box.maxX), y1=(int)Math.ceil(box.maxY), z1=(int)Math.ceil(box.maxZ);
        synchronized (index) {
            if (index.cells.isEmpty()) return java.util.List.of();
            java.util.ArrayList<Cell> result=null;
            if ((double)(x1-x0)*(y1-y0)*(z1-z0) > index.cells.size()) {
                for (var it=index.cells.long2ObjectEntrySet().fastIterator();it.hasNext();) {
                    var entry=it.next();
                    long key=entry.getLongKey();
                    int x=BlockPos.unpackLongX(key), y=BlockPos.unpackLongY(key), z=BlockPos.unpackLongZ(key);
                    if (x<x0 || x>=x1 || y<y0 || y>=y1 || z<z0 || z>=z1) continue;
                    if (result==null) result=new java.util.ArrayList<>();
                    result.add(new Cell(key,entry.getValue()));
                }
            } else {
                for (int x=x0;x<x1;x++) for (int y=y0;y<y1;y++) for(int z=z0;z<z1;z++) {
                    long key=BlockPos.asLong(x,y,z);
                    var owners=index.cells.get(key);
                    if (owners==null) continue;
                    if (result==null) result=new java.util.ArrayList<>();
                    result.add(new Cell(key,owners));
                }
            }
            return result==null ? java.util.List.of() : result;
        }
    }

    public static BlockHitResult closest(BlockView world,Vec3d start,Vec3d end,BlockPos cell,BlockState support,BlockHitResult best) {
        return DecorOverhangs.closest(world,start,end,cell,support,best,null);
    }
}
