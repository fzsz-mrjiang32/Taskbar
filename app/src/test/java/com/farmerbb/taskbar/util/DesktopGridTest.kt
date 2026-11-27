package com.farmerbb.taskbar.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopGridTest {

    @Test
    fun `empty list still reports a single page`() {
        val grid = DesktopGrid(6, 4, 0)

        assertEquals(1, grid.pageCount)
        assertEquals(24, grid.pageSize)
        assertEquals(-1, grid.indexAt(0, 0, 0))
    }

    @Test
    fun `page count rounds up partial pages`() {
        assertEquals(1, DesktopGrid(6, 4, 24).pageCount)
        assertEquals(2, DesktopGrid(6, 4, 25).pageCount)
        assertEquals(3, DesktopGrid(6, 4, 49).pageCount)
    }

    @Test
    fun `slots map to flat indices in row major order`() {
        val grid = DesktopGrid(4, 2, 16)

        assertEquals(0, grid.indexAt(0, 0, 0))
        assertEquals(3, grid.indexAt(0, 0, 3))
        assertEquals(4, grid.indexAt(0, 1, 0))
        assertEquals(8, grid.indexAt(1, 0, 0))
        assertEquals(15, grid.indexAt(1, 1, 3))
    }

    @Test
    fun `out of range slots return minus one`() {
        val grid = DesktopGrid(4, 2, 3)

        assertEquals(-1, grid.indexAt(0, 0, 3))
        assertEquals(-1, grid.indexAt(1, 0, 0))
        assertEquals(-1, grid.indexAt(-1, 0, 0))
        assertEquals(-1, grid.pageOf(3))
        assertEquals(-1, grid.pageOf(-1))
    }

    @Test
    fun `last page reports remaining item count`() {
        val grid = DesktopGrid(5, 2, 13)

        assertEquals(10, grid.itemCountOnPage(0))
        assertEquals(3, grid.itemCountOnPage(1))
        assertEquals(0, grid.itemCountOnPage(2))
    }

    @Test
    fun `invalid grid dimensions fall back to one cell`() {
        val grid = DesktopGrid(0, 0, 3)

        assertEquals(1, grid.pageSize)
        assertEquals(3, grid.pageCount)
        assertTrue(grid.pageOf(2) == 2)
    }
}
