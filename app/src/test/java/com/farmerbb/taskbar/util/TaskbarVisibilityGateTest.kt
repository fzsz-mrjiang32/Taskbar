package com.farmerbb.taskbar.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskbarVisibilityGateTest {

    @Test
    fun firstRequestAlwaysApplies() {
        val gate = TaskbarVisibilityGate()
        assertTrue(gate.shouldApply(TaskbarVisibilityGate.SHOWN, 1000L))
    }

    @Test
    fun duplicateRequestIsDropped() {
        val gate = TaskbarVisibilityGate()
        gate.record(TaskbarVisibilityGate.SHOWN, 1000L)

        assertFalse(gate.shouldApply(TaskbarVisibilityGate.SHOWN, 1001L))
        assertFalse(gate.shouldApply(TaskbarVisibilityGate.SHOWN, 5000L))
    }

    @Test
    fun rapidOppositeFlipIsDropped() {
        val gate = TaskbarVisibilityGate(350L)
        gate.record(TaskbarVisibilityGate.SHOWN, 1000L)

        // 300ms 后要求收起：属于抖动，丢掉
        assertFalse(gate.shouldApply(TaskbarVisibilityGate.HIDDEN, 1300L))
    }

    @Test
    fun oppositeFlipAfterIntervalApplies() {
        val gate = TaskbarVisibilityGate(350L)
        gate.record(TaskbarVisibilityGate.SHOWN, 1000L)

        assertTrue(gate.shouldApply(TaskbarVisibilityGate.HIDDEN, 1350L))
    }

    @Test
    fun forceBypassesDebounce() {
        val gate = TaskbarVisibilityGate(350L)
        gate.record(TaskbarVisibilityGate.SHOWN, 1000L)

        // 用户主动点了箭头，必须立刻响应
        assertTrue(gate.shouldApply(TaskbarVisibilityGate.HIDDEN, 1010L, true))
    }

    @Test
    fun syncDoesNotPostponeDebounceWindow() {
        val gate = TaskbarVisibilityGate(350L)
        gate.record(TaskbarVisibilityGate.SHOWN, 1000L)

        // 重复的空请求不能把限频窗口一直往后推，否则自动收起永远等不到
        gate.sync(TaskbarVisibilityGate.SHOWN)
        assertTrue(gate.shouldApply(TaskbarVisibilityGate.HIDDEN, 1350L))
        org.junit.Assert.assertEquals(1000L, gate.lastChangeAt)
    }

    @Test
    fun resetForgetsEverything() {
        val gate = TaskbarVisibilityGate()
        gate.record(TaskbarVisibilityGate.HIDDEN, 1000L)
        gate.reset()

        assertTrue(gate.shouldApply(TaskbarVisibilityGate.HIDDEN, 1001L))
        org.junit.Assert.assertEquals(TaskbarVisibilityGate.UNKNOWN, gate.state)
    }
}
