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
    fun `provider target cells are respected when within grid`() {
        // 1x4 的预定义尺寸必须原样保留，不再被硬编码成 2x2
        val option = WidgetSizeOption.fromProviderInfo(0, 0, 1, 4, 60, 60, 6, 4)
        assertEquals(1, option.spanX)
        assertEquals(4, option.spanY)

        // 超出网格的目标尺寸被忽略，回退到 minWidth/minHeight 推算（Launcher3 行为）
        val fallback = WidgetSizeOption.fromProviderInfo(120, 180, 8, 6, 60, 60, 6, 4)
        assertEquals(2, fallback.spanX)
        assertEquals(3, fallback.spanY)
    }

    @Test
    fun `provider min size uses launcher3 span formula with padding and spacing`() {
        // ceil((150 + 4 + 4) / (60 + 4)) = ceil(158/64) = 3
        assertEquals(3, WidgetSizeOption.fromProviderInfo(
                150, 100, 0, 0, 60, 60, 6, 4, 4, 4).spanX)
        // ceil((100 + 4 + 4) / (60 + 4)) = ceil(108/64) = 2
        assertEquals(2, WidgetSizeOption.fromProviderInfo(
                150, 100, 0, 0, 60, 60, 6, 4, 4, 4).spanY)

        // 无 padding/spacing 的简化路径：ceil(150/60)=3, ceil(100/60)=2
        val simple = WidgetSizeOption.fromProviderInfo(150, 100, 0, 0, 60, 60, 6, 4)
        assertEquals(3, simple.spanX)
        assertEquals(2, simple.spanY)
    }

    @Test
    fun `provider huge min size clamps to grid without filling it artificially`() {
        // 声明 1000dp 的 provider 按公式算出很多格，最终只收敛到网格上限
        val option = WidgetSizeOption.fromProviderInfo(1000, 1000, 0, 0, 60, 60, 6, 4)
        assertEquals(6, option.spanX)
        assertEquals(4, option.spanY)
        assertTrue(option.fits(6, 4))

        val small = WidgetSizeOption.fromProviderInfo(1000, 1000, 0, 0, 60, 60, 2, 2)
        assertEquals(2, small.spanX)
        assertEquals(2, small.spanY)
    }

    @Test
    fun `canResize respects resize mode flags`() {
        val NONE = 0
        val HORIZONTAL = 1
        val VERTICAL = 2
        val BOTH = 3

        assertFalse(WidgetSizeOption.canResize(NONE, HORIZONTAL))
        assertFalse(WidgetSizeOption.canResize(NONE, VERTICAL))
        assertTrue(WidgetSizeOption.canResize(HORIZONTAL, HORIZONTAL))
        assertFalse(WidgetSizeOption.canResize(HORIZONTAL, VERTICAL))
        assertTrue(WidgetSizeOption.canResize(BOTH, HORIZONTAL))
        assertTrue(WidgetSizeOption.canResize(BOTH, VERTICAL))
        // 未知值保守按可调处理
        assertTrue(WidgetSizeOption.canResize(-1, HORIZONTAL))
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
