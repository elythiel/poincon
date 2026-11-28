package xyz.martelle.poincon.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseJsonTest {

    private fun release(tag: String, vararg assets: Pair<String, String>, body: String = "") = """
        {"tag_name": "$tag", "body": ${org.json.JSONObject.quote(body)}, "assets": [${assets.joinToString(",") { (name, url) -> """{"name": "$name", "size": 3437852, "browser_download_url": "$url"}""" }}]}
    """.trimIndent()

    @Test
    fun `takes the version from the tag and the first APK asset`() {
        val parsed = ReleaseJson.parse(
            release(
                "v1.0.1",
                "notes.txt" to "https://github.com/elythiel/poincon/releases/download/v1.0.1/notes.txt",
                "poincon-1.0.1.apk" to "https://github.com/elythiel/poincon/releases/download/v1.0.1/poincon-1.0.1.apk",
            ),
        )!!
        assertEquals(Version(listOf(1, 0, 1)), parsed.version)
        assertEquals("https://github.com/elythiel/poincon/releases/download/v1.0.1/poincon-1.0.1.apk", parsed.apkUrl)
        assertEquals(3437852L, parsed.apkSize)
    }

    @Test
    fun `no APK, no dotted tag, a download elsewhere than github, or broken JSON give null`() {
        assertNull(ReleaseJson.parse(release("v1.0.1")))
        assertNull(ReleaseJson.parse(release("nightly", "p.apk" to "https://github.com/elythiel/poincon/releases/download/nightly/p.apk")))
        assertNull(ReleaseJson.parse(release("v1.0.1", "p.apk" to "https://evil.example/p.apk")))
        assertNull(ReleaseJson.parse("{not json"))
    }

    @Test
    fun `release notes come as plain text`() {
        val parsed = ReleaseJson.parse(
            release(
                "v1.0.3",
                "p.apk" to "https://github.com/elythiel/poincon/releases/download/v1.0.3/p.apk",
                body = "## What's new\r\n\r\n- **Release notes** before installing\r\n- Uses `Version` from the [tag](https://github.com)\r\n\r\n\r\n\r\nThanks",
            ),
        )!!
        assertEquals("What's new\n\n• Release notes before installing\n• Uses Version from the tag\n\nThanks", parsed.notes)
    }
}
