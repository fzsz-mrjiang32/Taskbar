package com.farmerbb.taskbar.util

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class FloatingWidgetSnapTest {

    @Test
    fun `snaps to nearest edge only within threshold`() {
        // 200px 宽的 widget 在 1000px 区域，中心在 x=40 -> 左边缘
        assertEquals(FloatingWidgetSnap.Edge.LEFT,
                FloatingWidgetSnap.resolve(0, 300, 80, 80, 1000, 800, 64))
        // 中心在右边缘附近
        assertEquals(FloatingWidgetSnap.Edge.RIGHT,
                FloatingWidgetSnap.resolve(920, 300, 80, 80, 1000, 800, 64))
        // 中心在顶部
        assertEquals(FloatingWidgetSnap.Edge.TOP,
                FloatingWidgetSnap.resolve(400, 0, 80, 80, 1000, 800, 64))
        // 中心在底部
        assertEquals(FloatingWidgetSnap.Edge.BOTTOM,
                FloatingWidgetSnap.resolve(400, 750, 80, 80, 1000, 800, 64))
        // 中间不吸附
        assertEquals(FloatingWidgetSnap.Edge.NONE,
                FloatingWidgetSnap.resolve(460, 360, 80, 80, 1000, 800, 64))
    }

    @Test
    fun `snapTo aligns widget exactly to the chosen edge`() {
        assertArrayEquals(intArrayOf(0, 100),
                FloatingWidgetSnap.snapTo(FloatingWidgetSnap.Edge.LEFT, 30, 100, 80, 80, 1000, 800))
        assertArrayEquals(intArrayOf(920, 100),
                FloatingWidgetSnap.snapTo(FloatingWidgetSnap.Edge.RIGHT, 930, 100, 80, 80, 1000, 800))
        assertArrayEquals(intArrayOf(400, 0),
                FloatingWidgetSnap.snapTo(FloatingWidgetSnap.Edge.TOP, 400, 20, 80, 80, 1000, 800))
        assertArrayEquals(intArrayOf(400, 720),
                FloatingWidgetSnap.snapTo(FloatingWidgetSnap.Edge.BOTTOM, 400, 750, 80, 80, 1000, 800))
        assertArrayEquals(intArrayOf(400, 300),
                FloatingWidgetSnap.snapTo(FloatingWidgetSnap.Edge.NONE, 400, 300, 80, 80, 1000, 800))
    }

    @Test
    fun `snapTo clamps vertical position within area`() {
        // 超出底部时被夹到 areaHeight - height
        assertArrayEquals(intArrayOf(0, 720),
                FloatingWidgetSnap.snapTo(FloatingWidgetSnap.Edge.LEFT, 0, 900, 80, 80, 1000, 800))
    }

    @Test
    fun `collapsedWidth shrinks to handle but never grows past expanded`() {
        assertEquals(48, FloatingWidgetSnap.collapsedWidth(400, 48))
        // 展开宽度比把手还窄时，收起宽度取展开宽度，不会反而变宽
        assertEquals(48, FloatingWidgetSnap.collapsedWidth(80, 48))
        assertEquals(1, FloatingWidgetSnap.collapsedWidth(0, 48))
    }
}
