package com.alkaidlab.sunshine.service

import org.junit.Assert.assertEquals
import org.junit.Test

class VirtualDesktopDensityTest {
    @Test fun lowResolutionSixteenByNineUsesTvFriendlyDensity() {
        assertEquals(160, VirtualDesktopDensity.defaultFor(960, 540))
        assertEquals(160, VirtualDesktopDensity.defaultFor(540, 960))
    }

    @Test fun densityScalesWithDesktopCanvasButDoesNotChangePixels() {
        assertEquals(200, VirtualDesktopDensity.defaultFor(1920, 1080))
        assertEquals(240, VirtualDesktopDensity.defaultFor(3840, 2160))
    }
}
