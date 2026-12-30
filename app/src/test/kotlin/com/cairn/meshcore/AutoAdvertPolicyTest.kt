package com.cairn.meshcore

import com.cairn.meshcore.data.session.RadioSessionManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoAdvertPolicyTest {
    private val thirtyMinMs = 30L * 60L * 1000L

    @Test
    fun disabledNeverSends() {
        assertFalse(RadioSessionManager.shouldSendAutoAdvert(enabled = false, lastAdvertMs = 0L, nowMs = 1_000_000L))
        assertFalse(RadioSessionManager.shouldSendAutoAdvert(enabled = false, lastAdvertMs = 1_000L, nowMs = 1_000L + thirtyMinMs * 2))
    }

    @Test
    fun firstConnectSendsWhenEnabled() {
        assertTrue(RadioSessionManager.shouldSendAutoAdvert(enabled = true, lastAdvertMs = 0L, nowMs = 1_000_000L))
    }

    @Test
    fun shorterThan30MinutesSkips() {
        val last = 10_000_000L
        assertFalse(RadioSessionManager.shouldSendAutoAdvert(enabled = true, lastAdvertMs = last, nowMs = last + thirtyMinMs - 1L))
        assertFalse(RadioSessionManager.shouldSendAutoAdvert(enabled = true, lastAdvertMs = last, nowMs = last + 5 * 60_000L))
    }

    @Test
    fun thirtyMinutesOrMoreSends() {
        val last = 10_000_000L
        assertTrue(RadioSessionManager.shouldSendAutoAdvert(enabled = true, lastAdvertMs = last, nowMs = last + thirtyMinMs))
        assertTrue(RadioSessionManager.shouldSendAutoAdvert(enabled = true, lastAdvertMs = last, nowMs = last + thirtyMinMs + 60_000L))
    }

    @Test
    fun clockRollbackStillSends() {
        val last = 10_000_000L
        assertTrue(RadioSessionManager.shouldSendAutoAdvert(enabled = true, lastAdvertMs = last, nowMs = last - 60_000L))
    }
}
