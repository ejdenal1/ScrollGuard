package com.reels.scrollguard.policy

import com.reels.scrollguard.policy.LaunchUrlResolver.ACTION_SEND
import com.reels.scrollguard.policy.LaunchUrlResolver.ACTION_VIEW
import com.reels.scrollguard.policy.LaunchUrlResolver.fromPastedText
import com.reels.scrollguard.policy.LaunchUrlResolver.resolve
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LaunchUrlResolverTest {

    @Test
    fun `view intent returns its data`() {
        assertEquals(
            "https://www.instagram.com/reel/ABC123/",
            resolve(ACTION_VIEW, "https://www.instagram.com/reel/ABC123/", null),
        )
    }

    @Test
    fun `view intent with blank data returns null`() {
        assertNull(resolve(ACTION_VIEW, "  ", null))
    }

    @Test
    fun `send intent extracts the shared url`() {
        assertEquals(
            "https://youtube.com/shorts/xyz789?si=abc",
            resolve(ACTION_SEND, null, "Watch this https://youtube.com/shorts/xyz789?si=abc ok"),
        )
    }

    @Test
    fun `send intent without url returns null`() {
        assertNull(resolve(ACTION_SEND, null, "no link here"))
    }

    @Test
    fun `unknown action returns null`() {
        assertNull(resolve("android.intent.action.MAIN", "https://www.instagram.com/", null))
    }

    @Test
    fun `pasted url with spaces is trimmed`() {
        assertEquals(
            "https://www.instagram.com/reel/ABC123/",
            fromPastedText("  https://www.instagram.com/reel/ABC123/ "),
        )
    }

    @Test
    fun `pasted url without scheme gets https`() {
        assertEquals("https://instagram.com/reel/ABC123", fromPastedText("instagram.com/reel/ABC123"))
    }

    @Test
    fun `pasted sentence with url returns the url`() {
        assertEquals("https://youtu.be/abc", fromPastedText("bak bunu izle https://youtu.be/abc"))
    }

    @Test
    fun `pasted text without a host returns null`() {
        assertNull(fromPastedText("hello"))
        assertNull(fromPastedText(""))
        assertNull(fromPastedText(null))
    }
}
