package com.oliver.daedalon.block;

import net.minecraft.util.math.Box;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class FountainRaisedBaseGeometryTest {
    @Test
    void allNineFootprintsRetainTheirOrderedBoxesAndFullBlockHeight() {
        // Coordinates from the original per-strip union in 1.1.8, small through large.
        verify(FountainBasinBlock.Style.GOTHIC, 264, 0x31be60d7, 0xe3801b72, 0xe789a954);
        verify(FountainBasinBlock.Style.GEORGIAN, 252, 0x4ce1dd24, 0x5e394a5b, 0x281e4770);
        verify(FountainBasinBlock.Style.GREEK, 259, 0xd0b2ff8f, 0xe0847478, 0x771f92cf);
    }

    private static void verify(FountainBasinBlock.Style style, int count, int... hashes) {
        for (var size : FountainBasinBlock.Size.values()) {
            var shape = FountainRaisedBaseGeometry.collision(style, size);
            assertSame(shape, FountainRaisedBaseGeometry.outline(style, size));
            var boxes = shape.getBoundingBoxes();
            assertEquals(count, boxes.size(), style + " " + size);
            assertEquals(hashes[size.ordinal()], boxes.hashCode(), style + " " + size);
            for (Box box : boxes) {
                assertEquals(0.0, box.minY);
                assertEquals(1.0, box.maxY);
            }
        }
    }
}
