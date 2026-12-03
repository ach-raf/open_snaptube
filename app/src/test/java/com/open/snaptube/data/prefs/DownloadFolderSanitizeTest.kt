package com.open.snaptube.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Test

/** Rules for user-typed download folders: relative, sane, no path traversal. */
class DownloadFolderSanitizeTest {

    @Test
    fun `plain name passes through`() {
        assertEquals("OpenSnaptube", SettingsStore.sanitizeDownloadFolder("OpenSnaptube"))
    }

    @Test
    fun `whitespace is trimmed`() {
        assertEquals("My Videos", SettingsStore.sanitizeDownloadFolder("  My Videos  "))
    }

    @Test
    fun `nested path with forward slashes is kept`() {
        assertEquals("Media/Reels", SettingsStore.sanitizeDownloadFolder("Media/Reels"))
    }

    @Test
    fun `backslashes become separators`() {
        assertEquals("Media/Reels", SettingsStore.sanitizeDownloadFolder("Media\\Reels"))
    }

    @Test
    fun `duplicate and edge separators collapse`() {
        assertEquals("A/B", SettingsStore.sanitizeDownloadFolder("/A//B/"))
    }

    @Test
    fun `dot segments are dropped`() {
        assertEquals("A/B", SettingsStore.sanitizeDownloadFolder("./A/../B"))
    }

    @Test
    fun `dotdot-only input is rejected`() {
        assertEquals("", SettingsStore.sanitizeDownloadFolder(".."))
        assertEquals("", SettingsStore.sanitizeDownloadFolder("../.."))
    }

    @Test
    fun `illegal filename characters are stripped`() {
        assertEquals("Videos 2026", SettingsStore.sanitizeDownloadFolder("Videos: *2026?\"<>|"))
    }

    @Test
    fun `blank input is rejected`() {
        assertEquals("", SettingsStore.sanitizeDownloadFolder(""))
        assertEquals("", SettingsStore.sanitizeDownloadFolder("   "))
        assertEquals("", SettingsStore.sanitizeDownloadFolder("///"))
    }

    @Test
    fun `result is capped at 120 characters`() {
        val long = "x".repeat(300)
        assertEquals(120, SettingsStore.sanitizeDownloadFolder(long).length)
    }

    @Test
    fun `plain dots inside names survive`() {
        // "Season 1.5" is a legal folder name; only lone "." / ".." segments are traversal
        assertEquals("Season 1.5", SettingsStore.sanitizeDownloadFolder("Season 1.5"))
    }
}
