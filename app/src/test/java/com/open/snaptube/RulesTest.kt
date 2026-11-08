package com.open.snaptube

import com.open.snaptube.domain.rules.Rules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    @Test
    fun mark_done_only_once() {
        assertTrue(Rules.canMarkDone(done = false, hasPendingEvent = false))
        assertFalse(Rules.canMarkDone(done = true, hasPendingEvent = false))
        assertFalse(Rules.canMarkDone(done = false, hasPendingEvent = true))
    }

    @Test
    fun logout_blocked_while_outbox_not_empty() {
        assertTrue(Rules.canLogout(0))
        assertFalse(Rules.canLogout(2))
    }
}
