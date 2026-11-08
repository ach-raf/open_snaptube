package com.open.snaptube

import com.open.snaptube.download.FriendlyError
import org.junit.Assert.assertEquals
import org.junit.Test

class FriendlyErrorTest {
    @Test fun botCheck() = assertEquals(
        FriendlyError.Kind.LOGIN_REQUIRED,
        FriendlyError.classify("ERROR: [youtube] x: Sign in to confirm you’re not a bot").kind)
    @Test fun instagramLogin() = assertEquals(
        FriendlyError.Kind.LOGIN_REQUIRED,
        FriendlyError.classify("ERROR: [Instagram] x: login required to view this content").kind)
    @Test fun unavailable() = assertEquals(
        FriendlyError.Kind.UNAVAILABLE,
        FriendlyError.classify("ERROR: [youtube] x: Video unavailable. This video is private").kind)
    @Test fun unsupported() = assertEquals(
        FriendlyError.Kind.UNSUPPORTED,
        FriendlyError.classify("ERROR: Unsupported URL: https://example.com/a").kind)
    @Test fun network() = assertEquals(
        FriendlyError.Kind.NETWORK,
        FriendlyError.classify("ERROR: Unable to download webpage: <urlopen error [Errno 7] No address associated with hostname>").kind)
    @Test fun blocked() = assertEquals(
        FriendlyError.Kind.OUTDATED_ENGINE,
        FriendlyError.classify("ERROR: unable to download video data: HTTP Error 403: Forbidden").kind)
    @Test fun unknownKeepsRaw() {
        val r = FriendlyError.classify("ERROR: weird thing")
        assertEquals(FriendlyError.Kind.UNKNOWN, r.kind)
        assertEquals("ERROR: weird thing", r.technical)
    }
}
