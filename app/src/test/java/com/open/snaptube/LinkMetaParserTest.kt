package com.open.snaptube

import com.open.snaptube.download.LinkMetaParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkMetaParserTest {
    @Test fun parsesVideo() {
        val json = """{"title":"Me at the zoo","uploader":"jawed","thumbnail":"https://i.ytimg.com/vi/x/hq.jpg","duration":19,"extractor_key":"Youtube","filesize_approx":1048576}"""
        val m = LinkMetaParser.parse(json)
        assertEquals("Me at the zoo", m.title); assertEquals("jawed", m.uploader)
        assertEquals(19L, m.durationSec); assertEquals("Youtube", m.site); assertEquals(false, m.isGallery)
    }
    @Test fun parsesPlaylistAsGallery() {
        val json = """{"_type":"playlist","title":"post","entries":[{"id":"1"},{"id":"2"},{"id":"3"}],"extractor_key":"Instagram"}"""
        val m = LinkMetaParser.parse(json)
        assertEquals(true, m.isGallery); assertEquals(3, m.entryCount)
    }
    @Test fun missingFieldsAreNull() {
        val m = LinkMetaParser.parse("""{"title":"x"}""")
        assertNull(m.thumbnail); assertNull(m.durationSec)
    }
    @Test fun heightsExtractedDescendingDedupedSkippingAudioOnly() {
        val json = """{"title":"x","formats":[
            {"height":720,"vcodec":"avc1"},
            {"height":1080,"vcodec":"vp9"},
            {"height":1080,"vcodec":"h263"},
            {"height":1440,"vcodec":"vp9"},
            {"height":null,"acodec":"mp4a","vcodec":"none"},
            {"acodec":"mp4a","vcodec":"none"}
        ]}"""
        val m = LinkMetaParser.parse(json)
        assertEquals(listOf(1440, 1080, 720), m.availableHeights)
    }
    @Test fun playlistWithoutFormatsHasNoHeights() {
        val m = LinkMetaParser.parse("""{"_type":"playlist","entries":[{"id":"1"},{"id":"2"}]}""")
        assertEquals(emptyList<Int>(), m.availableHeights)
    }
    @Test fun instagramCarouselWithNullImageEntriesIsGallery() {
        // what --flat-playlist --ignore-no-formats-error returns for an image carousel:
        // image entries come back as nulls, only video entries are real objects
        val json = """{"_type":"playlist","title":"Post by nicola","entries":[null,null,{"id":"v1","title":"Video by nicola"},null]}"""
        val m = LinkMetaParser.parse(json)
        assertEquals(true, m.isGallery)
        assertEquals(4, m.entryCount)
        assertEquals(emptyList<Int>(), m.availableHeights)
    }
    @Test fun instagramImagePostHasNoFormatsAndNoHeights() {
        // single image post with --ignore-no-formats-error: proper JSON, empty formats array
        val json = """{"_type":"video","id":"DcvzGw9xFWb","title":"Video by ifri__06","uploader":"IFRI","formats":[],"thumbnail":"https://x/1.jpg"}"""
        val m = LinkMetaParser.parse(json)
        assertEquals(false, m.isGallery)
        assertEquals(emptyList<Int>(), m.availableHeights)
        assertEquals("https://x/1.jpg", m.thumbnail)
    }
    @Test fun flatEntriesParseIntoTilesWithPositions() {
        val json = """{"_type":"playlist","title":"mix","entries":[
            {"id":"1","title":"first","thumbnail":"https://x/1.jpg"},
            {"id":"2","title":"second","thumbnails":[{"url":"https://x/t2.jpg"},{"url":"https://x/2.jpg"}]}
        ]}"""
        val m = LinkMetaParser.parse(json)
        assertEquals(2, m.entries.size)
        assertEquals(1, m.entries[0].index)
        assertEquals("first", m.entries[0].title)
        assertEquals("https://x/1.jpg", m.entries[0].thumbnail)
        // falls back to the thumbnails array when the flat thumbnail key is absent
        assertEquals(2, m.entries[1].index)
        assertEquals("https://x/t2.jpg", m.entries[1].thumbnail)
    }
    @Test fun nullEntriesBecomePlaceholderTilesThatNeedHydration() {
        // Instagram carousel under --flat-playlist: null image entries must still occupy their
        // position so the tile count matches and the hydration fetch knows there is work to do
        val json = """{"_type":"playlist","title":"post","entries":[null,null,{"id":"v1","title":"Video"},null]}"""
        val m = LinkMetaParser.parse(json)
        assertEquals(4, m.entries.size)
        assertEquals(listOf(1, 2, 3, 4), m.entries.map { it.index })
        assertNull(m.entries[0].thumbnail)
        assertEquals("Video", m.entries[2].title)
        assertEquals(true, m.needsEntryHydration())
    }
    @Test fun videoJsonHasNoEntriesAndNoHydration() {
        val m = LinkMetaParser.parse("""{"title":"x","thumbnail":"https://x/1.jpg"}""")
        assertEquals(emptyList<Any>(), m.entries)
        assertEquals(false, m.needsEntryHydration())
    }
    @Test fun fullGalleryEntriesNeedNoHydration() {
        val json = """{"_type":"playlist","title":"g","entries":[{"id":"1","thumbnail":"https://x/1.jpg"},{"id":"2","thumbnail":"https://x/2.jpg"}]}"""
        val m = LinkMetaParser.parse(json)
        assertEquals(false, m.needsEntryHydration())
    }
}
