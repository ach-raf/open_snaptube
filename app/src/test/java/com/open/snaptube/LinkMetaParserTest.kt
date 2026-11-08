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
}
