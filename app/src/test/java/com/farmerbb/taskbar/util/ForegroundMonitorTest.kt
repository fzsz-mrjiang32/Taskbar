package com.farmerbb.taskbar.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「桌面该不该因为前台切换而收起」的判定，与 Android 框架无关，可纯 JVM 验证。
 */
class ForegroundMonitorTest {

    private val own = "org.mrjiang32.farmerbb.taskbar"

    @Test
    fun `switching to another app after the grace period collapses the desktop`() {
        // 打开桌面 2 秒后，Firefox 被小组件里的链接拉起
        assertTrue(ForegroundMonitor.shouldCollapse(own, "org.mozilla.firefox", 1_000L, 3_000L))
    }

    @Test
    fun `our own windows never collapse the desktop`() {
        // 桌面自己、组件选择器等都是同一个包，不能把自己判成「切走了」
        assertFalse(ForegroundMonitor.shouldCollapse(own, own, 1_000L, 9_000L))
    }

    @Test
    fun `an event during the grace period is ignored`() {
        // 桌面刚弹出的瞬间会伴随一次窗口切换，这段窗口期内的上报必须丢掉，
        // 否则一打开桌面就会立刻自己收起来
        assertFalse(ForegroundMonitor.shouldCollapse(own, "org.mozilla.firefox", 1_000L, 1_200L))
    }

    @Test
    fun `a missing package name is ignored`() {
        assertFalse(ForegroundMonitor.shouldCollapse(own, null, 1_000L, 9_000L))
        assertFalse(ForegroundMonitor.shouldCollapse(own, "", 1_000L, 9_000L))
    }
}
