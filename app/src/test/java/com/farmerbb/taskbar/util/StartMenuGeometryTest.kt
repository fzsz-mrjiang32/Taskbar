package com.farmerbb.taskbar.util

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StartMenuGeometryTest {

    private val density = 2f

    @Test
    fun `menu size is clamped into the available area`() {
        val size = StartMenuGeometry.clampSize(5000, 5000, 1080, 1920, density)
        assertEquals(1080, size[0])
        assertEquals(1920, size[1])
    }

    @Test
    fun `menu size never goes below the minimum`() {
        val size = StartMenuGeometry.clampSize(10, 10, 1080, 1920, density)
        assertEquals((StartMenuGeometry.MIN_WIDTH_DP * density).toInt(), size[0])
        assertEquals((StartMenuGeometry.MIN_HEIGHT_DP * density).toInt(), size[1])
    }

    @Test
    fun `grid auto derives rows and columns from size`() {
        // 600px 宽 / 2 密度 = 300dp，item 72dp → 约 4 列；高度 400px → 200dp / 56dp ≈ 4 行
        val grid = StartMenuGeometry.resolveGrid(600, 400, 72, 56, 0, 0, density)
        assertEquals(4, grid[0])
        assertEquals(4, grid[1])
    }

    @Test
    fun `forced columns lock the column dimension`() {
        val grid = StartMenuGeometry.resolveGrid(600, 400, 72, 56, 0, 3, density)
        assertEquals(3, grid[1])
        assertTrue(grid[0] >= 1)
    }

    @Test
    fun `forced rows lock the row dimension`() {
        val grid = StartMenuGeometry.resolveGrid(600, 400, 72, 56, 2, 0, density)
        assertEquals(2, grid[0])
        assertTrue(grid[1] >= 1)
    }

    @Test
    fun `when both forced the column wins`() {
        val grid = StartMenuGeometry.resolveGrid(600, 400, 72, 56, 5, 3, density)
        assertArrayEquals(intArrayOf(4, 3), grid)
    }

    @Test
    fun `resize from left keeps size in bounds`() {
        val size = StartMenuGeometry.resize(600, 400, -5000, 0, true, false, 1080, 1920, density)
        assertTrue(size[0] >= (StartMenuGeometry.MIN_WIDTH_DP * density).toInt())
        assertTrue(size[0] <= 1080)
    }

    @Test
    fun `resize from top keeps size in bounds`() {
        val size = StartMenuGeometry.resize(600, 400, 0, 9999, false, true, 1080, 1920, density)
        assertTrue(size[1] <= 1920)
    }
}
