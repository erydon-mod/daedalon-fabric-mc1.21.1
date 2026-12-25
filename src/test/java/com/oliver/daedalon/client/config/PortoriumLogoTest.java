package com.oliver.daedalon.client.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PortoriumLogoTest {
    @Test
    void playsAllApprovedFramesAtTwentyFpsAndSkipsEmptyCells() {
        assertEquals(1820, PortoriumLogo.SHEET_HEIGHT);
        for (int i = 0; i < 156; i++) {
            assertEquals(i, PortoriumLogo.frameAt(i * 50L));
            assertEquals(i, PortoriumLogo.frameAt(i * 50L + 49));
        }
        assertEquals(0, PortoriumLogo.frameAt(156 * 50L));
    }

    @Test
    void headerFitsAboveTitleAndFallsBackToTextWhenNeeded() {
        for (int[] size : new int[][] {{320, 180}, {320, 240}, {640, 360}, {1920, 1080}}) {
            var panel = DaedalonConfigLayout.frame(size[0], size[1]);
            assertTrue(PortoriumLogo.fits(panel, true));
            assertFalse(PortoriumLogo.fits(panel, false));
            assertTrue(PortoriumLogo.WIDTH <= panel.contentWidth());
            assertTrue(PortoriumLogo.TOP + PortoriumLogo.HEIGHT < 43);
        }
        assertFalse(PortoriumLogo.fits(DaedalonConfigLayout.frame(128, 240), true));
        assertFalse(PortoriumLogo.fits(DaedalonConfigLayout.frame(320, 140), true));
    }
}
