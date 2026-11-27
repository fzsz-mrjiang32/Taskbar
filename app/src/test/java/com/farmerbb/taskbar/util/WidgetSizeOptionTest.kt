package com.farmerbb.taskbar.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSizeOptionTest {

    @Test
    fun `parse span pair`() {
        val option = WidgetSizeOption.parse("3,2")
        assertEquals(3, option.spanX)
        assertEquals(2, option.spanY)
        assertEquals("3,2", option.toSpanValue())
    }

    @Test
    fun `malformed input falls back to one by one`() {
        assertEquals("1,1", WidgetSizeOption.parse("garbage").toSpanValue())
        assertEquals("1,1", WidgetSizeOption.parse(null).toSpanValue())
        assertEquals("1,1", WidgetSizeOption.parse("2").toSpanValue())
    }

    @Test
    fun `fits respects grid bounds`() {
        assertTrue(WidgetSizeOption.parse("3,2").fits(6, 4))
        assertFalse(WidgetSizeOption.parse("7,2").fits(6, 4))
        assertFalse(WidgetSizeOption.parse("2,5").fits(6, 4))
    }

    @Test
    fun `clamp never exceeds grid and never drops below one`() {
        val clamped = WidgetSizeOption.parse("4,4").clamp(2, 3)
        assertEquals(2, clamped.spanX)
        assertEquals(3, clamped.spanY)

        val floored = WidgetSizeOption.parse("1,1").clamp(0, 0)
        assertEquals(1, floored.spanX)
        assertEquals(1, floored.spanY)
    }

    @Test
    fun `provider target cells take priority and are capped at four`() {
        val option = WidgetSizeOption.fromProviderInfo(0, 0, 3, 2, 60, 60, 6, 4)
        assertEquals(3, option.spanX)
        assertEquals(2, option.spanY)

        val huge = WidgetSizeOption.fromProviderInfo(0, 0, 8, 6, 60, 60, 8, 6)
        assertEquals(4, huge.spanX)
        assertEquals(4, huge.spanY)
    }

    @Test
    fun `provider min size in dp is converted to spans and rounded up`() {
        // 150dp 宽 / 60dp 每格 = 2.5 -> 3；100dp 高 / 60dp = 1.67 -> 2
        val option = WidgetSizeOption.fromProviderInfo(150, 100, 0, 0, 60, 60, 6, 4)
        assertEquals(3, option.spanX)
        assertEquals(2, option.spanY)
    }

    @Test
    fun `provider size never fills the whole grid and stays in bounds`() {
        // 声明 1000dp 的 provider 在 6x4 网格里最多占 4x4，不会铺满整屏
        val option = WidgetSizeOption.fromProviderInfo(1000, 1000, 0, 0, 60, 60, 6, 4)
        assertEquals(4, option.spanX)
        assertEquals(4, option.spanY)
        assertTrue(option.fits(6, 4))

        // 网格本身小于上限时收敛到网格
        val small = WidgetSizeOption.fromProviderInfo(1000, 1000, 0, 0, 60, 60, 2, 2)
        assertEquals(2, small.spanX)
        assertEquals(2, small.spanY)
    }

    @Test
    fun `px to dp uses density and never returns zero`() {
        // xhdpi(2.0): 360px -> 180dp
        assertEquals(180, WidgetSizeOption.pxToDp(360, 2.0f))
        // xxhdpi(3.0): 360px -> 120dp
        assertEquals(120, WidgetSizeOption.pxToDp(360, 3.0f))
        // 极小值保底为 1，避免把 1px 当成 0dp
        assertEquals(1, WidgetSizeOption.pxToDp(1, 3.0f))
    }
}
