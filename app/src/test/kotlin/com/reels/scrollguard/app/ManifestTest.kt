package com.reels.scrollguard.app

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class ManifestTest {

    @Test
    fun `manifest can see the official apps for their link settings`() {
        // Without <queries>, Android 11+ package visibility hides Instagram/YouTube from getPackageInfo.
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val queries = Regex("<queries>(.*?)</queries>", RegexOption.DOT_MATCHES_ALL)
            .find(manifest)?.groupValues?.get(1).orEmpty()
        assertTrue(queries.contains("\"com.instagram.android\""))
        assertTrue(queries.contains("\"com.google.android.youtube\""))
    }
}
