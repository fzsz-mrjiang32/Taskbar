package com.farmerbb.taskbar.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FloatingWidgetMetricsTest {

    @Test
    fun `initial size follows provider min size instead of the whole cell`() {
        // Firefox 搜索类组件：minHeight 只有 40dp，密度 2.0 → 80px，而不是整格 480px
        val width = FloatingWidgetMetrics.initialWidthPx(180, 0, 320, 2.0f, 1600)
        val height = FloatingWidgetMetrics.initialHeightPx(40, 0, 480, 2.0f, 3200)
        assertEquals(360, width)
        assertEquals(80, height)
    }

    @Test
    fun `target cells are used when the provider declares them`() {
        val width = FloatingWidgetMetrics.initialWidthPx(0, 4, 300, 2.0f, 2000)
        assertEquals(1200, width)
    }

    @Test
    fun `initial size clamps to the minimum and to the available area`() {
        assertEquals(FloatingWidgetMetrics.minWidthPx(1f),
                FloatingWidgetMetrics.initialWidthPx(10, 0, 0, 1f, 1080))
        assertEquals(1080, FloatingWidgetMetrics.initialWidthPx(9999, 0, 0, 1f, 1080))
        assertEquals(320, FloatingWidgetMetrics.initialHeightPx(9999, 0, 0, 1f, 320))
    }

    @Test
    fun `resize clamps to bounds`() {
        assertEquals(300, FloatingWidgetMetrics.resizeWidth(200, 100, 100, 400))
        assertEquals(100, FloatingWidgetMetrics.resizeWidth(200, -500, 100, 400))
        assertEquals(400, FloatingWidgetMetrics.resizeWidth(200, 500, 100, 400))
        assertEquals(100, FloatingWidgetMetrics.resizeHeight(200, -900, 100, 400))
    }

    @Test
    fun `span conversion rounds and never drops below one cell`() {
        assertEquals(1, FloatingWidgetMetrics.spanForSize(80, 400))
        assertEquals(1, FloatingWidgetMetrics.spanForSize(200, 400))
        assertEquals(3, FloatingWidgetMetrics.spanForSize(1200, 400))
        assertEquals(1, FloatingWidgetMetrics.spanForSize(100, 0))
    }

    @Test
    fun `edge handle is a slim pill and never wider than the widget`() {
        assertEquals(24, FloatingWidgetMetrics.edgeHandleWidthPx(800, 2.0f))
        assertEquals(20, FloatingWidgetMetrics.edgeHandleWidthPx(20, 2.0f))
        assertEquals(192, FloatingWidgetMetrics.edgeHandleHeightPx(2000, 2.0f))
        assertEquals(192, FloatingWidgetMetrics.edgeHandleHeightPx(600, 2.0f))
    }

    @Test
    fun `long press fires before the system recognizer`() {
        // 系统 500ms -> 提前 140ms
        assertEquals(360L, FloatingWidgetMetrics.longPressDelayMs(500))
        // 某些 ROM 是 400ms，仍然要抢在前面
        assertEquals(260L, FloatingWidgetMetrics.longPressDelayMs(400))
    }

    @Test
    fun `long press delay never drops below 200ms`() {
        assertEquals(200L, FloatingWidgetMetrics.longPressDelayMs(250))
        // 0 视为未知，按系统默认 500ms 处理
        assertEquals(360L, FloatingWidgetMetrics.longPressDelayMs(0))
    }
}
