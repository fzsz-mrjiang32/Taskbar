package com.farmerbb.taskbar.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The fork once forced the overlay to the 480dp "taskbar size" default. On a tablet that is
 * about a third of the screen, and collapsed/start-menu windows stayed that wide because the
 * upstream WRAP_CONTENT <-> MATCH_PARENT switching had been replaced. These checks keep the
 * upstream sizing semantics as the default and only allow a custom size when explicitly set.
 */
class TaskbarFoldingWidthTest {

    private fun moduleFile(path: String): File {
        val direct = File(path)
        return if(direct.exists()) direct else File("app/$path")
    }

    @Test
    fun taskbarWindowStartsWithWrapContent() {
        val source = moduleFile("src/main/java/com/farmerbb/taskbar/ui/TaskbarController.java").readText()
        val constructor = Regex(
            "new ViewParams\\(\\s*WindowManager\\.LayoutParams\\.WRAP_CONTENT,\\s*WindowManager\\.LayoutParams\\.WRAP_CONTENT,"
        )

        assertTrue(
            "taskbar window must start at content width/height like upstream",
            constructor.containsMatchIn(source)
        )
        assertTrue(
            "custom taskbar size must be opt-in",
            source.contains("pref.contains(PREF_TASKBAR_CUSTOM_WIDTH)")
        )
        assertTrue(
            "collapsing must restore WRAP_CONTENT, not a fixed dp width",
            source.contains("WindowManager.LayoutParams.WRAP_CONTENT);")
        )
    }

    @Test
    fun startMenuUsesResourceSizesByDefault() {
        val source = moduleFile("src/main/java/com/farmerbb/taskbar/ui/StartMenuController.java").readText()

        assertTrue(
            "custom start menu size must be opt-in",
            source.contains("pref.contains(PREF_START_MENU_CUSTOM_WIDTH)")
        )
        assertFalse(
            "start menu width must not be unconditionally overwritten",
            Regex("startMenuParams\\.width\\s*=\\s*menuWidth").containsMatchIn(
                source.replace(Regex("if\\(customSize\\)\\s*\\{[\\s\\S]*?\\n\\s*\\}"), "")
            )
        )
    }
}
