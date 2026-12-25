package com.oliver.daedalon.block;

import net.fabricmc.loader.api.metadata.CustomValue;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class CapitalShaftRotationTest {
    private static final List<CapitalTransition> SHAFTS =
            List.of(CapitalTransition.SQUARE_SHAFT, CapitalTransition.GOTHIC_SHAFT);

    @Test void onlyAnExplicitBooleanCapabilityEnablesShaftRotation() {
        assertFalse(CapitalSupportPlacement.supportsRotation(null));
        assertFalse(CapitalSupportPlacement.supportsRotation(value(CustomValue.CvType.STRING, true)));
        assertFalse(CapitalSupportPlacement.supportsRotation(value(CustomValue.CvType.BOOLEAN, false)));
        assertTrue(CapitalSupportPlacement.supportsRotation(value(CustomValue.CvType.BOOLEAN, true)));
    }

    private static CustomValue value(CustomValue.CvType type, boolean enabled) {
        return (CustomValue) Proxy.newProxyInstance(CustomValue.class.getClassLoader(),
                new Class<?>[]{CustomValue.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getType" -> type;
                    case "getAsBoolean" -> enabled;
                    default -> throw new AssertionError(method);
                });
    }

    @Test void shaftTurnPreservesIonicQuadrantAndManualCarvingEditsSurviveRefresh() {
        for (var shaft : SHAFTS) for (var current : CapitalOrientation.values()) {
            var turned = shaft.turnedShaft();
            var placed = turned.fitOrientation(CapitalTransition.NONE, current);
            assertEquals(current.degrees / 90 * 90 + 45, placed.degrees);
            assertSame(placed, turned.fitOrientation(shaft, current));
            assertEquals(current.degrees / 90 * 90, shaft.fitOrientation(turned, current).degrees);
            assertSame(current, shaft.fitOrientation(shaft, current));
            assertSame(current, turned.fitOrientation(turned, current));
            for (var unrelated : List.of(CapitalTransition.NONE, CapitalTransition.SQUARE,
                    CapitalTransition.GOTHIC, CapitalTransition.PILASTER_EAST)) {
                assertSame(unrelated, unrelated.turnedShaft());
                assertSame(current, unrelated.fitOrientation(turned, current));
            }
        }
    }

    @Test void everyCollarVertexTurnsWithTheShaftWithoutMovingItsDeckOrLargeFit() {
        for (var shaft : SHAFTS) {
            var turned = shaft.turnedShaft();
            assertNotSame(shaft, turned);
            assertSame(shaft, turned.straightProfile());
            assertSame(shaft.profile(CapitalBlock.Size.DOUBLE), turned.profile(CapitalBlock.Size.DOUBLE));
            var before = shaft.rings(CapitalBlock.Size.STANDARD);
            var after = turned.rings(CapitalBlock.Size.STANDARD);
            assertEquals(before[0].length, after[0].length);
            for (int ring = 0; ring < before.length; ring++) for (int i = 0; i < before[ring].length; i++) {
                double x = before[ring][i][0] - .5, z = before[ring][i][2] - .5;
                assertArrayEquals(new double[]{.5 + (x - z) / Math.sqrt(2), before[ring][i][1],
                        .5 + (x + z) / Math.sqrt(2)}, after[ring][i], 1e-9);
            }
            for (String style : List.of("byzantine", "corinthian", "gothic", "greek_ionic", "roman_composite", "tuscan"))
                assertEquals(CapitalFit.scale(style, shaft, CapitalBlock.Size.STANDARD),
                        CapitalFit.scale(style, turned, CapitalBlock.Size.STANDARD));
        }
    }
}
