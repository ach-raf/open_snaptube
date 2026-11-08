package com.open.snaptube.domain.rules

/**
 * Pure business rules (docs/PRD.md §Rules). No Android imports — every function here has a
 * JVM unit test in app/src/test. When a rule is needed in two places, it lives here ONCE.
 */
object Rules {
    /** An item can be marked done once: not already done, not already waiting for upload. */
    fun canMarkDone(done: Boolean, hasPendingEvent: Boolean): Boolean = !done && !hasPendingEvent

    /** Logging out with un-sent actions would lose them. */
    fun canLogout(pendingCount: Int): Boolean = pendingCount == 0
}
