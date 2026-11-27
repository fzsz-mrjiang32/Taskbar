package com.farmerbb.taskbar.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The fork must install side by side with the upstream Taskbar, so its application ID and every
 * cross-app identifier (broadcast actions, permissions, provider authorities) need the new
 * namespace. The Java/R package is deliberately left alone; it is not part of the installed
 * application's identity.
 */
class ApplicationIdentityTest {

    private fun moduleFile(path: String): File {
        val direct = File(path)
        return if(direct.exists()) direct else File("app/$path")
    }

    @Test
    fun applicationIdUsesTheForkNamespace() {
        val gradle = moduleFile("build.gradle").readText()

        assertTrue(
            "default applicationId must be the fork namespace",
            gradle.contains("applicationId \"org.mrjiang32.farmerbb.taskbar\"")
        )
        assertTrue(
            "free flavour must use the fork namespace",
            gradle.contains("free { applicationId \"org.mrjiang32.farmerbb.taskbar\" }")
        )
        assertTrue(
            "paid flavour must use the fork namespace",
            gradle.contains("paid { applicationId \"org.mrjiang32.farmerbb.taskbar.paid\" }")
        )
        assertTrue(
            "BASE_APPLICATION_ID must point at the fork",
            gradle.contains("BASE_APPLICATION_ID\", \"\\\"org.mrjiang32.farmerbb.taskbar\\\"\"")
        )
        assertTrue(
            "the external support library must keep its original package",
            gradle.contains("SUPPORT_APPLICATION_ID\", \"\\\"com.farmerbb.taskbar.support\\\"\"")
        )
    }

    @Test
    fun actionStringsAreNamespacedToTheFork() {
        val constants = moduleFile("src/main/java/com/farmerbb/taskbar/util/Constants.java").readText()
        val actions = Regex("\"org\\.mrjiang32\\.farmerbb\\.taskbar\\.[A-Z_]+\"")
            .findAll(constants).count()

        assertTrue("expected at least 40 namespaced actions, found $actions", actions >= 40)
        assertFalse(
            "stale upstream action strings would leak broadcasts to the other app",
            Regex("\"com\\.farmerbb\\.taskbar\\.[A-Z_]+\"").containsMatchIn(constants)
        )
    }

    @Test
    fun manifestIdentifiersAreNamespacedToTheFork() {
        for(path in listOf(
            "src/playstore/AndroidManifest.xml",
            "src/androidx86/AndroidManifest.xml"
        )) {
            val manifest = moduleFile(path).readText()
            val stale = Regex(
                "android:(name|permission|authorities)=\"com\\.farmerbb\\.taskbar\\.[^\"]*\""
            ).findAll(manifest).filter {
                !it.value.contains("com.farmerbb.taskbar.support")
            }.toList()

            assertTrue("$path still has stale identifiers: ${stale.map { it.value }}", stale.isEmpty())
        }
    }

    @Test
    fun appLabelDistinguishesTheFork() {
        for(path in listOf(
            "src/main/res/values/strings.xml",
            "src/main/res/values-zh-rCN/strings.xml"
        )) {
            val strings = moduleFile(path).readText()
            assertTrue(
                "$path must give the fork a distinguishable label",
                Regex("<string name=\"tb_app_name\">[^<]*MrJiang32[^<]*</string>").containsMatchIn(strings)
            )
        }
    }
}
