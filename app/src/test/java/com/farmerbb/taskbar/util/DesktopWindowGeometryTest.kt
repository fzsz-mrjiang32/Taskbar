package com.farmerbb.taskbar.util

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopWindowGeometryTest {

    private val density = 2f

    @Test
    fun `without custom size uses the default full rect`() {
        val rect = DesktopWindowGeometry.resolve(
                2000, 1200,
                0, 48, 2000, 1100,
                0, 0, -1, -1,
                density)

        assertArrayEquals(intArrayOf(0, 48, 2000, 1100), rect)
    }

    @Test
    fun `custom size is converted from dp to px`() {
        val rect = DesktopWindowGeometry.resolve(
                2000, 1200,
                0, 0, 2000, 1200,
                600, 400, 100, 150,
                density)

        assertArrayEquals(intArrayOf(200, 300, 1200, 800), rect)
    }

    @Test
    fun `custom size is clamped to the screen`() {
        val rect = DesktopWindowGeometry.resolve(
                1000, 800,
                0, 0, 1000, 800,
                5000, 5000, 0, 0,
                density)

        assertEquals(1000, rect[2])
        assertEquals(800, rect[3])
    }

    @Test
    fun `custom size never goes below the minimum`() {
        val rect = DesktopWindowGeometry.resolve(
                2000, 1200,
                0, 0, 2000, 1200,
                40, 40, 0, 0,
                density)

        assertEquals((DesktopWindowGeometry.MIN_WIDTH_DP * density).toInt(), rect[2])
        assertEquals((DesktopWindowGeometry.MIN_HEIGHT_DP * density).toInt(), rect[3])
    }

    @Test
    fun `offscreen position keeps part of the window visible`() {
        val rect = DesktopWindowGeometry.resolve(
                2000, 1200,
                0, 0, 2000, 1200,
                500, 400, 100000, 100000,
                density)

        // 允许大部分拖出屏幕，但必须留一条可抓回来的边
        assertTrue(rect[0] < 2000)
        assertTrue(rect[1] < 1200)
        assertTrue(rect[0] + rect[2] > 0)
    }

    @Test
    fun `toDp round trips the pixel rect`() {
        val dp = DesktopWindowGeometry.toDp(200, 300, 1200, 800, density)
        assertArrayEquals(intArrayOf(600, 400, 100, 150), dp)
    }
}
