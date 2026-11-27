package com.farmerbb.taskbar.ui

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the two visual regressions that were reported against the settings screen and the
 * taskbar: a switch whose checked state is invisible on the coloured toolbar, and a collapse
 * button that is stretched instead of being a fixed square.
 */
class TaskbarUiRegressionTest {

    private fun moduleFile(path: String): File {
        val direct = File(path)
        return if(direct.exists()) direct else File("app/$path")
    }

    private fun resourceColor(name: String): Int {
        val colors = moduleFile("src/main/res/values/colors.xml")
        assertTrue("colors.xml not found at ${colors.absolutePath}", colors.exists())

        val match = Regex("<color name=\"$name\">#([0-9a-fA-F]{6,8})</color>")
            .find(colors.readText())

        assertTrue("missing color $name", match != null)

        val hex = match!!.groupValues[1]
        val value = hex.toLong(16)
        return if(hex.length == 6) (0xFF000000L or value).toInt() else value.toInt()
    }

    private fun luminance(color: Int): Double {
        fun channel(value: Int): Double {
            val normalized = value / 255.0
            return if(normalized <= 0.03928) normalized / 12.92
            else Math.pow((normalized + 0.055) / 1.055, 2.4)
        }

        return 0.2126 * channel((color shr 16) and 0xFF) +
                0.7152 * channel((color shr 8) and 0xFF) +
                0.0722 * channel(color and 0xFF)
    }

    /** Flattens a translucent colour over an opaque background, as the screen would show it. */
    private fun composite(overlay: Int, background: Int): Int {
        val alpha = ((overlay ushr 24) and 0xFF) / 255.0

        fun blend(shift: Int): Int {
            val foreground = (overlay shr shift) and 0xFF
            val under = (background shr shift) and 0xFF
            return Math.round(foreground * alpha + under * (1 - alpha)).toInt()
        }

        return (0xFF shl 24) or (blend(16) shl 16) or (blend(8) shl 8) or blend(0)
    }

    private fun contrast(first: Int, second: Int): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    @Test
    fun `checked switch thumb contrasts with the toolbar primary colour`() {
        val thumbOn = resourceColor("tb_switch_thumb_on")
        val primary = resourceColor("tb_colorPrimary")

        assertTrue(
            "checked thumb must stay visible on the action bar (contrast was ${contrast(thumbOn, primary)})",
            contrast(thumbOn, primary) >= 3.0
        )
    }

    @Test
    fun `checked and unchecked switch states are visually distinct`() {
        val thumbOn = resourceColor("tb_switch_thumb_on")
        val thumbOff = resourceColor("tb_switch_thumb_off")
        val trackOn = resourceColor("tb_switch_track_on")
        val trackOff = resourceColor("tb_switch_track_off")

        assertNotEquals(thumbOn, thumbOff)
        assertNotEquals(trackOn, trackOff)

        val primary = resourceColor("tb_colorPrimary")
        val visibleTrackOn = composite(trackOn, primary)
        val visibleTrackOff = composite(trackOff, primary)

        assertTrue(
            "on and off tracks must differ in brightness once drawn on the toolbar",
            Math.abs(luminance(visibleTrackOn) - luminance(visibleTrackOff)) > 0.02
        )
    }

    @Test
    fun `switch uses the dedicated tint style instead of the theme accent`() {
        val layout = moduleFile("src/main/res/layout/tb_switch_layout.xml").readText()

        assertTrue(layout.contains("@style/Taskbar.Switch"))
    }

    @Test
    fun `collapse buttons keep a fixed square size in every taskbar layout`() {
        val layouts = listOf(
            "tb_taskbar_left.xml",
            "tb_taskbar_right.xml",
            "tb_taskbar_vertical.xml",
            "tb_taskbar_top_vertical.xml"
        )

        for(layoutName in layouts) {
            val content = moduleFile("src/main/res/layout/$layoutName").readText()
            val buttons = Regex("<Button[^>]*?/?>", RegexOption.DOT_MATCHES_ALL)
                .findAll(content)
                .map { it.value }
                .filter { it.contains("hide_taskbar_button") }
                .toList()

            assertTrue("$layoutName has no collapse button", buttons.isNotEmpty())

            for(button in buttons) {
                assertTrue(
                    "$layoutName: collapse button must use the fixed-size style",
                    button.contains("@style/Taskbar.CollapseButton")
                )
                assertTrue(
                    "$layoutName: collapse button must not be taller than it is wide",
                    button.contains("android:layout_width=\"@dimen/tb_base_size_collapse_button\"")
                            && button.contains("android:layout_height=\"@dimen/tb_base_size_collapse_button\"")
                )
            }
        }
    }
}
