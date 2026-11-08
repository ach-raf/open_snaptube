package com.open.snaptube.ui.components

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The removal-undo window semantics: a removed row is only committed (deleted) when its
 * window elapses or is displaced by a newer removal — never on undo, never before the user
 * has had the chance to act. These rules are the fix for the stuck/clobbered undo bar.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RemovalUndoWindowTest {

    private class Recorder {
        val deleted = mutableListOf<Long>()
        fun onDelete(id: Long) {
            deleted += id
        }
    }

    @Test
    fun `window elapsed commits the delete`() = runTest {
        val rec = Recorder()
        val window = RemovalUndoWindow(this, rec::onDelete, windowMs = 4_000)

        window.begin(7)
        assertEquals(listOf<Long>(), rec.deleted) // nothing deleted while the window is open
        assertEquals(7L, window.pending.value)

        advanceTimeBy(4_000)
        runCurrent() // tasks scheduled exactly at the boundary
        assertEquals(listOf(7L), rec.deleted)
        assertNull(window.pending.value)
    }

    @Test
    fun `undo keeps the row — nothing is ever deleted`() = runTest {
        val rec = Recorder()
        val window = RemovalUndoWindow(this, rec::onDelete, windowMs = 4_000)

        window.begin(7)
        window.undo()
        assertNull(window.pending.value)

        advanceTimeBy(10_000) // well past the window: the cancelled timer must not fire
        runCurrent()
        assertEquals(listOf<Long>(), rec.deleted)
    }

    @Test
    fun `second removal commits the first immediately and responds instantly`() = runTest {
        val rec = Recorder()
        val window = RemovalUndoWindow(this, rec::onDelete, windowMs = 4_000)

        window.begin(1)
        advanceTimeBy(1_000) // user hesitates, then removes another row mid-window
        window.begin(2)

        // the first row is committed right away — no 4s wait, no queueing
        assertEquals(listOf(1L), rec.deleted)
        assertEquals(2L, window.pending.value)

        advanceTimeBy(4_000)
        runCurrent()
        assertEquals(listOf(1L, 2L), rec.deleted)
    }

    @Test
    fun `undo of the second row still keeps it`() = runTest {
        val rec = Recorder()
        val window = RemovalUndoWindow(this, rec::onDelete, windowMs = 4_000)

        window.begin(1)
        window.begin(2) // commits 1
        window.undo()

        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(listOf(1L), rec.deleted) // 2 was undone, 1 was displaced
        assertNull(window.pending.value)
    }

    @Test
    fun `undo after the window elapsed is a harmless no-op`() = runTest {
        val rec = Recorder()
        val window = RemovalUndoWindow(this, rec::onDelete, windowMs = 4_000)

        window.begin(7)
        advanceTimeBy(4_000) // committed already
        runCurrent()
        window.undo()

        assertEquals(listOf(7L), rec.deleted)
        assertNull(window.pending.value)
    }
}
