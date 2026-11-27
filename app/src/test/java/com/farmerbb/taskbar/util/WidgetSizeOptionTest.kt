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
}
