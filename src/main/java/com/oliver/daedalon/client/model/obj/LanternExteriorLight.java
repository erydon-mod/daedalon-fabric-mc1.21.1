package com.oliver.daedalon.client.model.obj;

/** Estimates light reaching the outside of the stone shell with the lantern itself removed. */
final class LanternExteriorLight {
    @FunctionalInterface
    interface Sampler {
        int get(int x, int y, int z);
    }

    // Both sizes fit within two cells of the owner, including the hanging foot's lower sample.
    // One unlit padding cell on every side stops the flood without wrapping across rows.
    private static final int RADIUS = 2;
    private static final int ROW = 2 * RADIUS + 3;
    private static final int LAYER = ROW * ROW;
    private final int[] packed = new int[LAYER * ROW];
    private final int[] limit = new int[LAYER * ROW];
    private final Sampler light, emission;

    LanternExteriorLight(Sampler light, Sampler emission) {
        this.light = light;
        this.emission = emission;
    }

    void rebuild(int owner) {
        int highest = 0;
        for (int y = -RADIUS; y <= RADIUS; y++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                for (int x = -RADIUS; x <= RADIUS; x++) {
                    int cell = index(x, y, z);
                    int measured = light.get(x, y, z);
                    int block = measured & 15;
                    int distance = Math.abs(x) + Math.abs(y) + Math.abs(z);
                    // Only a stronger reading proves there is another source. An adjacent
                    // torch can tie a Bright lantern's level 14 throughout its entire side.
                    int seed = block > owner - distance ? block : 0;
                    if (distance == 1 && seed == 0 && block > 0) {
                        seed = Math.min(block, emission.get(x, y, z));
                    }
                    limit[cell] = block;
                    packed[cell] = (measured & 0xf0) | seed;
                    highest = Math.max(highest, seed);
                }
            }
        }

        // Reconstruct the weaker light hidden by the owner's falloff. Visit brighter
        // cells first and never spread through a darker barrier than the world allows.
        for (int level = highest; level > 1; level--) {
            for (int i = LAYER; i < packed.length - LAYER; i++) {
                if ((packed[i] & 15) != level) continue;
                spread(i - 1, level - 1);
                spread(i + 1, level - 1);
                spread(i - ROW, level - 1);
                spread(i + ROW, level - 1);
                spread(i - LAYER, level - 1);
                spread(i + LAYER, level - 1);
            }
        }
    }

    private void spread(int cell, int level) {
        int value = Math.min(level, limit[cell]);
        if (value > (packed[cell] & 15)) packed[cell] = (packed[cell] & 0xf0) | value;
    }

    int sample(int x, int y, int z) {
        return packed[index(x, y, z)];
    }

    private static int index(int x, int y, int z) {
        return ((y + RADIUS + 1) * ROW + z + RADIUS + 1) * ROW + x + RADIUS + 1;
    }
}
