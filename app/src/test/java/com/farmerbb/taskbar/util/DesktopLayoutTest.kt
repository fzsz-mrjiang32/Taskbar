package com.farmerbb.taskbar.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopLayoutTest {

    @Test
    fun `empty layout always has one page`() {
        val layout = DesktopLayout(6, 4)
        assertEquals(1, layout.pageCount)
        assertNull(layout.occupantAt(0, 0, 0))
    }

    @Test
    fun `app occupies exactly one cell`() {
        val layout = DesktopLayout(6, 4)
        val item = DesktopItem.app("pkg/.Act", "App", 0, 1, 2)
        assertTrue(layout.add(item))

        assertNotNull(layout.occupantAt(0, 1, 2))
        assertNull(layout.occupantAt(0, 1, 3))
        assertFalse(layout.canPlace(DesktopItem.app("pkg/.B", "B", 0, 1, 2), 0, 1, 2))
    }

    @Test
    fun `widget spans multiple cells and blocks overlap`() {
        val layout = DesktopLayout(6, 4)
        val widget = DesktopItem.widget(7, "p/.W", "W", 0, 0, 0, 2, 2, false)
        assertTrue(layout.add(widget))

        assertNotNull(layout.occupantAt(0, 0, 0))
        assertNotNull(layout.occupantAt(0, 1, 1))
        assertNull(layout.occupantAt(0, 0, 2))
        assertFalse(layout.canPlace(DesktopItem.app("pkg/.B", "B", 0, 0, 1), 0, 0, 1))
    }

    @Test
    fun `out of bounds placement is rejected`() {
        val layout = DesktopLayout(4, 2)
        val big = DesktopItem.widget(1, "p/.W", "W", 0, 1, 3, 2, 2, false)
        assertFalse(layout.canPlace(big, 0, 1, 3))
        assertNull(layout.findFreeSlot(0, 5, 1))
    }

    @Test
    fun `floating widget does not occupy grid cells`() {
        val layout = DesktopLayout(4, 2)
        val floating = DesktopItem.widget(9, "p/.W", "W", 0, 0, 0, 2, 2, true)
        assertTrue(layout.add(floating))

        assertNull(layout.occupantAt(0, 0, 0))
        assertTrue(layout.canPlace(DesktopItem.app("pkg/.A", "A", 0, 0, 0), 0, 0, 0))
    }

    @Test
    fun `auto add spills to a new page when full`() {
        val layout = DesktopLayout(1, 1)
        assertNotNull(layout.addAuto(DesktopItem.app("pkg/.A", "A", 0, 0, 0)))

        val second = layout.addAuto(DesktopItem.app("pkg/.B", "B", 0, 0, 0))
        assertNotNull(second)
        assertEquals(1, second.page)
        assertEquals(2, layout.pageCount)
    }

    @Test
    fun `remove widget by id frees its cells`() {
        val layout = DesktopLayout(4, 2)
        layout.add(DesktopItem.widget(7, "p/.W", "W", 0, 0, 0, 2, 1, false))

        assertTrue(layout.removeWidget(7))
        assertNull(layout.occupantAt(0, 0, 0))
        assertFalse(layout.removeWidget(7))
    }

    @Test
    fun `serialize round trip preserves all fields`() {
        val layout = DesktopLayout(8, 4)
        layout.add(DesktopItem.app("pkg/.A", "App;name", 0, 0, 0))
        layout.add(DesktopItem.widget(42, "p/.W", "Weather\nNow", 0, 1, 2, 2, 2, true))

        val stored = DesktopLayout.serializeAll(layout.items)
        val restored = DesktopLayout.deserializeAll(stored)

        assertEquals(2, restored.size)
        assertEquals("App;name", restored[0].label)
        assertEquals("Weather\nNow", restored[1].label)
        assertEquals(42, restored[1].appWidgetId)
        assertTrue(restored[1].floating)
        assertEquals(2, restored[1].spanX)
    }

    @Test
    fun `pixel coordinates clamp into grid cells for drag drop`() {
        assertEquals(0, DesktopLayout.clampColumn(-10, 100, 5))
        assertEquals(0, DesktopLayout.clampColumn(0, 100, 5))
        assertEquals(2, DesktopLayout.clampColumn(50, 100, 5))
        assertEquals(4, DesktopLayout.clampColumn(999, 100, 5))
        assertEquals(0, DesktopLayout.clampColumn(50, 0, 5))

        assertEquals(0, DesktopLayout.clampRow(-10, 100, 4))
        assertEquals(2, DesktopLayout.clampRow(50, 100, 4))
        assertEquals(3, DesktopLayout.clampRow(999, 100, 4))
    }

    @Test
    fun `floating widget state fields survive serialization`() {
        val floating = DesktopItem.widget(9, "p/.W", "W", 0, 0, 0, 1, 4, true)
        floating.pinned = true
        floating.collapsed = true
        floating.resizable = false
        floating.floatWidthDp = 420
        floating.floatHeightDp = 180

        val restored = DesktopLayout.deserializeAll(DesktopLayout.serializeAll(listOf(floating)))[0]
        assertEquals(true, restored.pinned)
        assertEquals(true, restored.collapsed)
        assertEquals(false, restored.resizable)
        assertEquals(420, restored.floatWidthDp)
        assertEquals(180, restored.floatHeightDp)
        assertEquals(1, restored.spanX)
        assertEquals(4, restored.spanY)
    }

    @Test
    fun `legacy thirteen field records still deserialize without float size`() {
        val legacy = "W;0;0;0;2;2;true;7;p/.W;Weather;true;false;true"
        val restored = DesktopItem.deserialize(legacy)
        assertNotNull(restored)
        assertEquals(true, restored!!.pinned)
        assertEquals(0, restored.floatWidthDp)
        assertEquals(0, restored.floatHeightDp)
    }

    @Test
    fun `legacy ten field records still deserialize`() {
        // 旧版本十字段格式（无 pinned/collapsed/resizable）必须兼容
        val legacy = "W;0;0;0;2;2;false;7;p/.W;Weather"
        val restored = DesktopItem.deserialize(legacy)
        assertNotNull(restored)
        assertEquals(7, restored!!.appWidgetId)
        assertEquals(false, restored.pinned)
        assertEquals(true, restored.resizable)
    }

    @Test
    fun `malformed records are skipped on deserialize`() {
        val restored = DesktopLayout.deserializeAll("garbage\nA|bad\n${DesktopItem.app("pkg/.A", "A", 0, 0, 0).serialize()}")
        assertEquals(1, restored.size)
    }
}
