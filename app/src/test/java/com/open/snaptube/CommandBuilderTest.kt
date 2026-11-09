package com.open.snaptube

import com.open.snaptube.data.local.DownloadItemEntity
import com.open.snaptube.download.CommandBuilder
import com.open.snaptube.domain.model.DownloadType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandBuilderTest {

    private fun item(
        url: String = "https://youtube.com/watch?v=abc",
        type: DownloadType = DownloadType.VIDEO,
        container: String = "",
        quality: String = "best",
        bitrate: String = "best",
    ) = DownloadItemEntity(
        id = 1, url = url, title = "t", type = type,
        container = container, quality = quality, bitrate = bitrate,
        createdAt = 0,
    )

    private fun args(request: com.open.snaptube.engine.models.YTDLRequest): List<String> =
        request.buildCommand()

    @Test
    fun `direct image url is detected as image`() {
        assertEquals(DownloadType.IMAGE, CommandBuilder.detectType("https://i.imgur.com/x.jpg"))
        assertEquals(DownloadType.IMAGE, CommandBuilder.detectType("https://site.com/a/b.PNG?x=1"))
        assertEquals(DownloadType.IMAGE, CommandBuilder.detectType("https://site.com/pic.webp#frag"))
        assertEquals(DownloadType.VIDEO, CommandBuilder.detectType("https://youtube.com/watch?v=abc"))
        assertEquals(DownloadType.VIDEO, CommandBuilder.detectType("https://instagram.com/reel/Cxyz/"))
    }

    @Test
    fun `video download requests merged best video plus audio`() {
        val cmd = args(CommandBuilder.buildRequest(item(), "/tmp/dl", null))
        val f = cmd[cmd.indexOf("-f") + 1]
        assertTrue("expected bv+ba selector with b fallback, got $f", f.endsWith("+ba/bv*+ba/b"))
        assertTrue(cmd.contains("--merge-output-format"))
        assertTrue(cmd.contains("-x").not())
        assertTrue(cmd.contains("-P"))
    }

    @Test
    fun `video quality caps the height`() {
        val cmd = args(CommandBuilder.buildRequest(item(quality = "720"), "/tmp/dl", null))
        val f = cmd[cmd.indexOf("-f") + 1]
        assertTrue("expected height<=720 selector, got $f", f.contains("height<=720"))
    }

    @Test
    fun `audio download extracts and converts`() {
        val cmd = args(CommandBuilder.buildRequest(item(type = DownloadType.AUDIO, container = "mp3", bitrate = "320"), "/tmp/dl", null))
        assertTrue(cmd.contains("-x"))
        assertTrue(cmd.contains("--audio-format") && cmd.contains("mp3"))
        assertTrue(cmd.contains("--audio-quality") && cmd.contains("320K"))
    }

    @Test
    fun `image download does no format selection or postprocessing`() {
        val cmd = args(CommandBuilder.buildRequest(item(url = "https://site.com/pic.png", type = DownloadType.IMAGE), "/tmp/dl", null))
        assertFalse("image download must not pass -f", cmd.contains("-f"))
        assertFalse("image download must not pass -x", cmd.contains("-x"))
        assertFalse("image download must not embed thumbnails", cmd.contains("--embed-thumbnail"))
        assertTrue(cmd.contains("--no-playlist"))
    }

    @Test
    fun `gallery download allows playlists`() {
        val cmd = args(CommandBuilder.buildRequest(item(type = DownloadType.GALLERY), "/tmp/dl", null))
        assertTrue(cmd.contains("--yes-playlist"))
        assertFalse("gallery must not pass --no-playlist", cmd.contains("--no-playlist"))
        val o = cmd[cmd.indexOf("-o") + 1]
        assertTrue("gallery output should be numbered per entry, got $o", o.contains("%(playlist_index)s"))
    }

    @Test
    fun `instagram post url matcher`() {
        assertTrue(CommandBuilder.isInstagramPostUrl("https://www.instagram.com/p/DffYUlsDnQ1/"))
        assertTrue(CommandBuilder.isInstagramPostUrl("https://instagram.com/reel/De7PmTIupS_/"))
        assertTrue(CommandBuilder.isInstagramPostUrl("http://m.instagram.com/tv/abc123"))
        assertTrue(CommandBuilder.isInstagramPostUrl("https://www.instagram.com/p/DcvzGw9xFWb?utm=x"))
        assertFalse("explore pages are not posts", CommandBuilder.isInstagramPostUrl("https://www.instagram.com/explore/tags/kotlin/"))
        assertFalse(CommandBuilder.isInstagramPostUrl("https://www.instagram.com/accounts/login/"))
        assertFalse(CommandBuilder.isInstagramPostUrl("https://youtube.com/watch?v=abc"))
    }

    @Test
    fun `instagram image post uses the thumbnail shim`() {
        val url = "https://www.instagram.com/p/DcvzGw9xFWb/"
        val cmd = args(CommandBuilder.buildRequest(item(url = url, type = DownloadType.IMAGE), "/tmp/dl", null))
        assertTrue(cmd.contains("--ignore-no-formats-error"))
        assertTrue(cmd.contains("--write-thumbnail"))
        assertTrue("jpg conversion expected", cmd.contains("--convert-thumbnails") && cmd.contains("jpg"))
        assertFalse("shim image download must not pass -f", cmd.contains("-f"))
        assertFalse("shim image download must not pass -x", cmd.contains("-x"))
        assertTrue(cmd.contains("--no-playlist"))
        assertTrue(CommandBuilder.usesImageShim(item(url = url, type = DownloadType.IMAGE)))
    }

    @Test
    fun `instagram gallery post uses the thumbnail shim with playlist numbering`() {
        val url = "https://www.instagram.com/p/DffYUlsDnQ1/"
        val cmd = args(CommandBuilder.buildRequest(item(url = url, type = DownloadType.GALLERY), "/tmp/dl", null))
        assertTrue(cmd.contains("--ignore-no-formats-error"))
        assertTrue(cmd.contains("--write-thumbnail"))
        assertTrue(cmd.contains("--yes-playlist"))
        val o = cmd[cmd.indexOf("-o") + 1]
        assertTrue("gallery output should stay numbered, got $o", o.contains("%(playlist_index)s"))
        assertTrue(CommandBuilder.usesImageShim(item(url = url, type = DownloadType.GALLERY)))
    }

    @Test
    fun `gallery selection passes playlist items`() {
        val cmd = args(
            CommandBuilder.buildRequest(
                item(type = DownloadType.GALLERY).copy(selectedItems = listOf(1, 3, 4, 5)),
                "/tmp/dl",
                null,
            )
        )
        val spec = cmd[cmd.indexOf("--playlist-items") + 1]
        assertEquals("1,3-5", spec)
        // selection only makes sense with the full playlist allowed
        assertTrue(cmd.contains("--yes-playlist"))
    }

    @Test
    fun `gallery without selection passes no playlist items`() {
        val cmd = args(CommandBuilder.buildRequest(item(type = DownloadType.GALLERY), "/tmp/dl", null))
        assertFalse("no selection must not restrict the playlist", cmd.contains("--playlist-items"))
    }

    @Test
    fun `playlist items spec compresses ranges and ignores junk`() {
        assertEquals("1,3-5", CommandBuilder.playlistItemsSpec(listOf(1, 3, 4, 5)))
        assertEquals("2", CommandBuilder.playlistItemsSpec(listOf(2)))
        assertEquals("1-4,7,9-10", CommandBuilder.playlistItemsSpec(listOf(3, 1, 2, 4, 10, 9, 7)))
        assertEquals("2-3", CommandBuilder.playlistItemsSpec(listOf(0, 2, -1, 3)))
        assertEquals(null, CommandBuilder.playlistItemsSpec(emptyList()))
        assertEquals(null, CommandBuilder.playlistItemsSpec(listOf(0, -5)))
    }

    @Test
    fun `video and audio downloads ignore gallery selection`() {
        val video = args(
            CommandBuilder.buildRequest(
                item(type = DownloadType.VIDEO).copy(selectedItems = listOf(1, 2)),
                "/tmp/dl",
                null,
            )
        )
        assertFalse("selection must not leak into video downloads", video.contains("--playlist-items"))
        val audio = args(
            CommandBuilder.buildRequest(
                item(type = DownloadType.AUDIO).copy(selectedItems = listOf(1, 2)),
                "/tmp/dl",
                null,
            )
        )
        assertFalse("selection must not leak into audio downloads", audio.contains("--playlist-items"))
    }

    @Test
    fun `non instagram image download keeps the plain generic path`() {
        val cmd = args(CommandBuilder.buildRequest(item(url = "https://site.com/pic.png", type = DownloadType.IMAGE), "/tmp/dl", null))
        assertFalse(cmd.contains("--ignore-no-formats-error"))
        assertFalse(cmd.contains("--write-thumbnail"))
        assertFalse(
            "non-instagram item must not use the shim",
            CommandBuilder.usesImageShim(item(url = "https://site.com/pic.png", type = DownloadType.IMAGE)),
        )
    }

    @Test
    fun `instagram video reel keeps the normal video path`() {
        val url = "https://www.instagram.com/reel/De7PmTIupS_/"
        val cmd = args(CommandBuilder.buildRequest(item(url = url, type = DownloadType.VIDEO), "/tmp/dl", null))
        assertTrue(cmd.contains("-f"))
        assertFalse(cmd.contains("--ignore-no-formats-error"))
        assertFalse(
            "video reels must not use the shim",
            CommandBuilder.usesImageShim(item(url = url, type = DownloadType.VIDEO)),
        )
    }

    @Test
    fun `auto type follows preview metadata`() {
        val post = "https://www.instagram.com/p/DffYUlsDnQ1/"
        val reel = "https://www.instagram.com/reel/De7PmTIupS_/"
        // carousel: playlist with entries wins over everything
        assertEquals(
            DownloadType.GALLERY,
            CommandBuilder.resolveAutoType(post, DownloadType.VIDEO, isGallery = true, hasVideoFormats = false),
        )
        // image post: no video formats on an instagram post URL
        assertEquals(
            DownloadType.IMAGE,
            CommandBuilder.resolveAutoType(post, DownloadType.VIDEO, isGallery = false, hasVideoFormats = false),
        )
        // video post/reel: formats present, stays VIDEO
        assertEquals(
            DownloadType.VIDEO,
            CommandBuilder.resolveAutoType(reel, DownloadType.VIDEO, isGallery = false, hasVideoFormats = true),
        )
        // non-instagram URLs are never auto-switched to IMAGE
        assertEquals(
            DownloadType.VIDEO,
            CommandBuilder.resolveAutoType("https://youtube.com/watch?v=abc", DownloadType.VIDEO, isGallery = false, hasVideoFormats = false),
        )
        // a user-picked type is kept
        assertEquals(
            DownloadType.AUDIO,
            CommandBuilder.resolveAutoType(post, DownloadType.AUDIO, isGallery = false, hasVideoFormats = false),
        )
    }

    @Test
    fun `cookies file is passed only when provided`() {
        val withCookies = args(CommandBuilder.buildRequest(item(), "/tmp/dl", "/cache/cookies.txt"))
        assertTrue(withCookies.contains("--cookies") && withCookies.contains("/cache/cookies.txt"))
        val withoutCookies = args(CommandBuilder.buildRequest(item(), "/tmp/dl", null))
        assertFalse(withoutCookies.contains("--cookies"))
    }

    @Test
    fun `target dir is passed to -P`() {
        val cmd = args(CommandBuilder.buildRequest(item(), "/storage/emulated/0/Download/OpenSnaptube", null))
        assertTrue(cmd.contains("/storage/emulated/0/Download/OpenSnaptube"))
    }

    @Test
    fun `title print requested before download`() {
        val cmd = args(CommandBuilder.buildRequest(item(url = "https://youtu.be/x"), "/d", null))
        assertTrue(
            "expected before_dl TITLE print, got ${cmd.joinToString(" ")}",
            cmd.joinToString(" ").contains("before_dl:TITLE=%(title)s"),
        )
    }

    @Test
    fun `title line parsed`() = assertEquals("Me at the zoo", CommandBuilder.parseTitleLine("TITLE=Me at the zoo"))

    @Test
    fun `non title lines ignored`() = assertEquals(null, CommandBuilder.parseTitleLine("[download] 10%"))

    @Test
    fun `speed and eta text composed`() = assertEquals(
        "1.20MiB/s · 0:31 left",
        CommandBuilder.speedEtaText("[download]  42.0% of 10MiB at 1.20MiB/s ETA 00:31", 31),
    )

    @Test
    fun `size label parsed from progress line`() = assertEquals(
        "10MiB",
        CommandBuilder.sizeLabel("[download]  42.0% of 10MiB at 1.20MiB/s ETA 00:31"),
    )

    @Test
    fun `size label handles approximate marker`() = assertEquals(
        "4.51MiB",
        CommandBuilder.sizeLabel("[download]   3.5% of ~ 4.51MiB at  610.52KiB/s ETA 00:12"),
    )

    @Test
    fun `size label null without size`() = assertEquals(
        null,
        CommandBuilder.sizeLabel("[download] Destination: video.mp4"),
    )
}
