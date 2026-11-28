package com.farmerbb.taskbar.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** rc6: 纯 JVM 单测——组件类别外观覆盖的序列化、分类与取值。 */
class WidgetAppearanceOverrideTest {

    @Test
    fun categorize_byProviderAndLabel() {
        assertEquals(WidgetAppearanceOverride.CATEGORY_SEARCH,
                WidgetAppearanceOverride.categorize("com.google.android.search", "Google Search"))
        assertEquals(WidgetAppearanceOverride.CATEGORY_SEARCH,
                WidgetAppearanceOverride.categorize("org.mozilla.firefox", "Firefox"))
        assertEquals(WidgetAppearanceOverride.CATEGORY_PLAYER,
                WidgetAppearanceOverride.categorize("com.spotify.music", "Spotify"))
        assertEquals(WidgetAppearanceOverride.CATEGORY_PLAYER,
                WidgetAppearanceOverride.categorize("com.google.android.youtube", "YouTube"))
        assertEquals(WidgetAppearanceOverride.CATEGORY_OTHER,
                WidgetAppearanceOverride.categorize("com.example.clock", "Clock"))
    }

    @Test
    fun serialize_roundTrip() {
        val o = WidgetAppearanceOverride()
        o.set(WidgetAppearanceOverride.CATEGORY_SEARCH, WidgetAppearanceOverride.PARAM_EXPOSE, 40)
        o.set(WidgetAppearanceOverride.CATEGORY_SEARCH, WidgetAppearanceOverride.PARAM_RADIUS, 28)
        o.set(WidgetAppearanceOverride.CATEGORY_PLAYER, WidgetAppearanceOverride.PARAM_EXPOSE, 8)

        val restored = WidgetAppearanceOverride.deserialize(o.serialize())
        assertEquals(Integer.valueOf(40),
                restored.get(WidgetAppearanceOverride.CATEGORY_SEARCH, WidgetAppearanceOverride.PARAM_EXPOSE))
        assertEquals(Integer.valueOf(28),
                restored.get(WidgetAppearanceOverride.CATEGORY_SEARCH, WidgetAppearanceOverride.PARAM_RADIUS))
        assertEquals(Integer.valueOf(8),
                restored.get(WidgetAppearanceOverride.CATEGORY_PLAYER, WidgetAppearanceOverride.PARAM_EXPOSE))
        assertNull(restored.get(WidgetAppearanceOverride.CATEGORY_PLAYER, WidgetAppearanceOverride.PARAM_RADIUS))
    }

    @Test
    fun clearOverride_fallsBackToNull() {
        val o = WidgetAppearanceOverride()
        o.set(WidgetAppearanceOverride.CATEGORY_OTHER, WidgetAppearanceOverride.PARAM_EXPOSE, 20)
        assertEquals(Integer.valueOf(20),
                o.get(WidgetAppearanceOverride.CATEGORY_OTHER, WidgetAppearanceOverride.PARAM_EXPOSE))
        o.set(WidgetAppearanceOverride.CATEGORY_OTHER, WidgetAppearanceOverride.PARAM_EXPOSE, null)
        assertNull(o.get(WidgetAppearanceOverride.CATEGORY_OTHER, WidgetAppearanceOverride.PARAM_EXPOSE))
    }

    @Test
    fun deserialize_malformed_isSafe() {
        val o = WidgetAppearanceOverride.deserialize("search=expose:abc|garbage||player=radius:16")
        assertNull(o.get(WidgetAppearanceOverride.CATEGORY_SEARCH, WidgetAppearanceOverride.PARAM_EXPOSE))
        assertEquals(Integer.valueOf(16),
                o.get(WidgetAppearanceOverride.CATEGORY_PLAYER, WidgetAppearanceOverride.PARAM_RADIUS))
    }
}
