package com.farmerbb.taskbar.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopBackgroundTest {

    @Test
    fun `transparent preset yields zero alpha`() {
        assertEquals(0, DesktopBackground.parse("transparent"))
        assertEquals(0, DesktopBackground.parse("blur"))
        assertTrue(DesktopBackground.isTransparent(DesktopBackground.parse("transparent")))
    }

    @Test
    fun `dark and light presets are opaque`() {
        val dark = DesktopBackground.parse("dark")
        val light = DesktopBackground.parse("light")

        assertFalse(DesktopBackground.isTransparent(dark))
        assertFalse(DesktopBackground.isTransparent(light))
        assertTrue(dark != light)
    }

    @Test
    fun `hex values parse with and without alpha`() {
        assertEquals(0xFFFF0000.toInt(), DesktopBackground.parse("#ff0000"))
        assertEquals(0x80112233.toInt(), DesktopBackground.parse("#80112233"))
    }

    @Test
    fun `invalid values fall back to dark`() {
        assertEquals(DesktopBackground.parse("dark"), DesktopBackground.parse("not-a-color"))
        assertEquals(DesktopBackground.parse("dark"), DesktopBackground.parse(null))
    }

    @Test
    fun `gradient preset only applies to dark`() {
        assertTrue(DesktopBackground.isGradientPreset("dark"))
        assertTrue(DesktopBackground.isGradientPreset(null))
        assertFalse(DesktopBackground.isGradientPreset("light"))
        assertFalse(DesktopBackground.isGradientPreset("#112233"))
    }

    @Test
    fun `custom color values written by settings are parsed correctly`() {
        // 自定义颜色对话框写入的是 #RRGGBB / #AARRGGBB，parse 必须能直接消费
        assertEquals(0xFF336699.toInt(), DesktopBackground.parse("#336699"))
        assertEquals(0x40AABBCC.toInt(), DesktopBackground.parse("#40AABBCC"))
        // 大写输入也应支持
        assertEquals(0xFFAABBCC.toInt(), DesktopBackground.parse("#AABBCC"))
        // custom 字面量（对话框取消时不会落盘，但保险起见）不能显示成彩色
        assertEquals(DesktopBackground.parse("dark"), DesktopBackground.parse("custom"))
    }
}
