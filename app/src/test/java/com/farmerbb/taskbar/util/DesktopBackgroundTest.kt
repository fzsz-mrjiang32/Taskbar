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
}
