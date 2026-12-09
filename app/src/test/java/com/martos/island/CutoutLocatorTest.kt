package com.martos.island

import org.junit.Assert.assertEquals
import org.junit.Test

class CutoutLocatorTest {
    @Test fun centers_on_cutout() {
        assertEquals(540, CutoutLocator.centerX(1080, IntRectLike(520, 30, 560, 70)))
    }

    @Test fun no_cutout_centers_on_screen() {
        assertEquals(540, CutoutLocator.centerX(1080, null))
    }

    @Test fun cutout_center_y_is_middle_of_cutout() {
        assertEquals(50, CutoutLocator.centerY(IntRectLike(520, 30, 560, 70), statusBarPx = 120))
    }

    @Test fun no_cutout_center_y_is_middle_of_status_bar() {
        assertEquals(60, CutoutLocator.centerY(null, statusBarPx = 120))
    }
}
