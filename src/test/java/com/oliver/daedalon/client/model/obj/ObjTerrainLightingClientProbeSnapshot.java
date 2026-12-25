package com.oliver.daedalon.client.model.obj;

import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;

import java.lang.reflect.Field;

/** Checks the applied Sodium mixin against a controlled render snapshot in the live client. */
final class ObjTerrainLightingClientProbeSnapshot {
    private ObjTerrainLightingClientProbeSnapshot() { }

    static boolean verify() {
        if (!FabricLoader.getInstance().isModLoaded("sodium")) {
            return false;
        }
        require(DecorLightView.class.isAssignableFrom(LevelSlice.class), "Sodium did not apply the decor light mixin");

        try {
            // Use a private snapshot so this works at the title screen without touching a world.
            LevelSlice slice = new LevelSlice(null);
            var origin = new BlockPos(-64, -32, -48);
            field("originBlockX").setInt(slice, origin.getX());
            field("originBlockY").setInt(slice, origin.getY());
            field("originBlockZ").setInt(slice, origin.getZ());
            field("volume").set(slice, new BlockBox(origin.getX() + 14, origin.getY() + 14, origin.getZ() + 14,
                    origin.getX() + 33, origin.getY() + 33, origin.getZ() + 33));

            DecorLightView view = DecorLightView.class.cast(slice);
            BlockPos sample = origin.add(35, 4, 25);
            require(view.daedalon$packedLight(sample) == -1, "Uninitialized snapshot must be unavailable");

            var arrays = (ChunkNibbleArray[][]) field("lightArrays").get(slice);
            ChunkNibbleArray[] section = arrays[LevelSlice.getLocalSectionIndex(2, 0, 1)];
            ChunkNibbleArray block = new ChunkNibbleArray();
            ChunkNibbleArray sky = new ChunkNibbleArray();
            block.set(3, 4, 9, 7);
            sky.set(3, 4, 9, 12);
            section[LightType.BLOCK.ordinal()] = block;
            section[LightType.SKY.ordinal()] = sky;

            require(slice.getLightLevel(LightType.BLOCK, sample) == 0 && slice.getLightLevel(LightType.SKY, sample) == 0,
                    "Fixture must reach beyond Sodium's regular light query margin");
            require(view.daedalon$packedLight(sample) == 0xC7, "Neighbor snapshot lost its block or sky light");

            section[LightType.SKY.ordinal()] = null;
            require(view.daedalon$packedLight(sample) == 7, "No-sky snapshot must retain block light");
            require(view.daedalon$packedLight(origin.west()) == -1
                            && view.daedalon$packedLight(origin.up(48)) == -1
                            && view.daedalon$packedLight(origin.south(48)) == -1,
                    "Outside the copied section volume must be unavailable");
            return true;
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Could not prepare the Sodium snapshot probe", failure);
        }
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field field = LevelSlice.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
