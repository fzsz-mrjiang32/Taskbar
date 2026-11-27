package com.farmerbb.taskbar.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import androidx.test.core.app.ApplicationProvider
import com.farmerbb.taskbar.R
import com.farmerbb.taskbar.widget.DesktopPager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Inflates the real layouts so that measurement and resource wiring are verified without a
 * device. This catches the class of bug that only shows up at runtime, such as a collapse
 * button that inherits the taskbar height instead of staying square.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TaskbarLayoutInflationTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun inflate(layoutId: Int, widthDp: Int = 1280, heightDp: Int = 800): View {
        val themed = context.createConfigurationContext(context.resources.configuration).apply {
            setTheme(R.style.Taskbar)
        }

        val view = LayoutInflater.from(themed).inflate(layoutId, null)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthDp, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(heightDp, View.MeasureSpec.AT_MOST)
        )
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        return view
    }

    @Test
    fun `collapse button keeps a square size in the horizontal taskbar`() {
        val layout = inflate(R.layout.tb_taskbar_left)
        val button = layout.findViewById<Button>(R.id.hide_taskbar_button)

        val expected = context.resources.getDimensionPixelSize(R.dimen.tb_base_size_collapse_button)

        assertNotNull(button)
        assertEquals(expected, button.measuredWidth)
        assertEquals(expected, button.measuredHeight)
    }

    @Test
    fun `collapse button keeps a square size in the vertical taskbar`() {
        val layout = inflate(R.layout.tb_taskbar_vertical)
        val button = layout.findViewById<Button>(R.id.hide_taskbar_button)

        val expected = context.resources.getDimensionPixelSize(R.dimen.tb_base_size_collapse_button)

        assertEquals(expected, button.measuredWidth)
        assertEquals(expected, button.measuredHeight)
    }

    @Test
    fun `overlay desktop exposes the launcher surfaces`() {
        val layout = inflate(R.layout.tb_overlay_desktop, 1080, 1920)

        assertNotNull(layout.findViewById<View>(R.id.desktop_scrim))
        assertNotNull(layout.findViewById<ViewGroup>(R.id.desktop_pages))
        assertNotNull(layout.findViewById<ViewGroup>(R.id.desktop_indicator))
        assertNotNull(layout.findViewById<ViewGroup>(R.id.desktop_dock))
        assertNotNull(layout.findViewById<DesktopPager>(R.id.desktop_pager))
        assertNotNull(layout.findViewById<EditText>(R.id.desktop_search))
        assertNotNull(layout.findViewById<ImageView>(R.id.desktop_close))
        assertNotNull(layout.findViewById<View>(R.id.desktop_add_widget))
        assertNotNull(layout.findViewById<View>(R.id.desktop_drawer))
        assertTrue(layout.findViewById<View>(R.id.desktop_pager).measuredHeight > 0)
    }

    @Test
    fun `widget picker exposes preview grid and empty state`() {
        val layout = inflate(R.layout.tb_desktop_widget_picker, 1080, 1920)

        assertNotNull(layout.findViewById<android.widget.GridView>(R.id.widget_picker_grid))
        assertNotNull(layout.findViewById<View>(R.id.widget_picker_empty))

        val item = inflate(R.layout.tb_desktop_widget_picker_item, 240, 240)
        assertNotNull(item.findViewById<ImageView>(R.id.widget_preview))
        assertNotNull(item.findViewById<android.widget.TextView>(R.id.widget_label))
    }
}
