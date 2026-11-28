package com.farmerbb.taskbar.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 回归：ListPreference 把值写成 String，而代码用 getInt 读取时，
 * SharedPreferencesImpl.getInt 会抛 ClassCastException，把进程带走。
 */
class PrefCompatTest {

    @Test
    fun `reads int from string written by ListPreference`() {
        assertEquals(3, PrefCompat.parseInt("3", 5))
        assertEquals(0, PrefCompat.parseInt(" 0 ", 5))
    }

    @Test
    fun `falls back when string is not numeric`() {
        assertEquals(7, PrefCompat.parseInt("dark", 7))
        assertEquals(7, PrefCompat.parseInt("", 7))
    }

    @Test
    fun `accepts boxed numbers and booleans`() {
        assertEquals(4, PrefCompat.parseInt(4, 0))
        assertEquals(1, PrefCompat.parseInt(true, 0))
        assertEquals(0, PrefCompat.parseInt(false, 1))
    }

    @Test
    fun `handles null and unknown types`() {
        assertEquals(9, PrefCompat.parseInt(null, 9))
        assertEquals(9, PrefCompat.parseInt(Any(), 9))
    }

    @Test
    fun `reads boolean from string`() {
        assertTrue(PrefCompat.parseBoolean("true", false))
        assertTrue(PrefCompat.parseBoolean("TRUE", false))
        assertFalse(PrefCompat.parseBoolean("false", true))
    }

    @Test
    fun `boolean falls back for unknown strings`() {
        assertTrue(PrefCompat.parseBoolean("yes", true))
        assertFalse(PrefCompat.parseBoolean("yes", false))
        assertTrue(PrefCompat.parseBoolean(null, true))
    }
}
