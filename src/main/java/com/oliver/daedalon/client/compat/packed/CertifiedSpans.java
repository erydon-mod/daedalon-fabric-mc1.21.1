package com.oliver.daedalon.client.compat.packed;

import java.util.Arrays;

/**
 * One region, one VBO and one render pass. Match the actual vertex interval, even when a material
 * renderer copies, subsets or reorders the original range commands.
 */
public final class CertifiedSpans {
    private int[] bases = new int[0], elements = new int[0];
    private byte[] patterns = new byte[0];
    private long[] order = new long[0];
    private int recorded, sorted;
    private boolean validInput, ready;

    public void reset(int capacity) {
        if (bases.length < capacity) {
            bases = new int[capacity];
            elements = new int[capacity];
            patterns = new byte[capacity];
            order = new long[capacity];
        }
        recorded = 0;
        sorted = 0;
        validInput = true;
        ready = false;
    }

    public void record(int i, int base, int count, byte pattern) {
        if (!validInput || i != recorded || i >= bases.length) {
            validInput = false;
            return;
        }
        bases[i] = base;
        elements[i] = count;
        patterns[i] = pattern;
        recorded++;
    }

    public void verifySlot(int i, int actualBase, int actualCount, long actualPointer) {
        if (i >= recorded) return;
        if (actualPointer != 0 || bases[i] != actualBase || elements[i] != actualCount)
            patterns[i] = 0;
    }

    public void seal(int sourceSize) {
        if (!validInput || recorded != sourceSize) return;
        for (int i = 0; i < recorded; i++) {
            if (bases[i] < 0 || elements[i] <= 0 || elements[i] % 6 != 0) return;
            order[i] = (long) bases[i] << 32 | i;
        }
        Arrays.sort(order, 0, recorded);
        long end = -1;
        for (int i = 0; i < recorded; i++) {
            int slot = (int) order[i];
            if (bases[slot] < end) return;
            end = bases[slot] + 4L * (elements[slot] / 6);
        }
        sorted = recorded;
        ready = true;
    }

    public int resolve(int index, boolean sameBatch, int base, int count, long pointer) {
        if (!ready || pointer != 0 || base < 0 || count <= 0 || count % 6 != 0) return 0;
        if (sameBatch && index < recorded && bases[index] == base && elements[index] == count)
            return patterns[index];
        int lo = 0, hi = sorted;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (bases[(int) order[mid]] <= base) lo = mid + 1;
            else hi = mid;
        }
        if (lo == 0) return 0;
        int slot = (int) order[lo - 1];
        long offset = (long) base - bases[slot];
        return offset % 4 == 0 && offset + 4L * (count / 6) <= 4L * (elements[slot] / 6)
                ? patterns[slot]
                : 0;
    }
}
