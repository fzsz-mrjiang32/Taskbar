package com.farmerbb.taskbar.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

import com.farmerbb.taskbar.util.Constants.POSITION_BOTTOM_LEFT
import com.farmerbb.taskbar.util.Constants.POSITION_BOTTOM_RIGHT
import com.farmerbb.taskbar.util.Constants.POSITION_BOTTOM_VERTICAL_LEFT
import com.farmerbb.taskbar.util.Constants.POSITION_TOP_LEFT
import com.farmerbb.taskbar.util.Constants.POSITION_TOP_VERTICAL_RIGHT

class DesktopGeometryTest {

    private val width = 1920
    private val height = 1080
    private val statusBar = 24
    private val taskbar = 90

    @Test
    fun `bottom taskbar leaves the bar strip uncovered`() {
        val geometry = DesktopGeometry.calculate(
            width, height, statusBar, POSITION_BOTTOM_LEFT, taskbar, false, true
        )

        assertEquals(0, geometry.x)
        assertEquals(statusBar, geometry.y)
        assertEquals(width, geometry.width)
        assertEquals(height - statusBar - taskbar, geometry.height)
        assertTrue(geometry.y + geometry.height <= height - taskbar)
    }

    @Test
    fun `top taskbar starts below the bar`() {
        val geometry = DesktopGeometry.calculate(
            width, height, statusBar, POSITION_TOP_LEFT, taskbar, true, false
        )

        assertEquals(taskbar, geometry.y)
        assertEquals(height - taskbar, geometry.height)
    }

    @Test
    fun `left vertical taskbar offsets the desktop horizontally`() {
        val geometry = DesktopGeometry.calculate(
            width, height, statusBar, POSITION_BOTTOM_VERTICAL_LEFT, taskbar, false, true
        )

        assertEquals(taskbar, geometry.x)
        assertEquals(width - taskbar, geometry.width)
        assertEquals(height - statusBar, geometry.height)
    }

    @Test
    fun `right vertical taskbar shrinks the desktop from the right`() {
        val geometry = DesktopGeometry.calculate(
            width, height, statusBar, POSITION_TOP_VERTICAL_RIGHT, taskbar, true, false
        )

        assertEquals(0, geometry.x)
        assertEquals(width - taskbar, geometry.width)
    }

    @Test
    fun `geometry never collapses to zero or negative size`() {
        val geometry = DesktopGeometry.calculate(
            100, 100, 0, POSITION_BOTTOM_RIGHT, 5000, false, false
        )

        assertTrue(geometry.width > 0)
        assertTrue(geometry.height > 0)
    }
}
