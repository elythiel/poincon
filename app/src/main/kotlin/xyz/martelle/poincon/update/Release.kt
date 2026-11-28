package xyz.martelle.poincon.update

import org.json.JSONException
import org.json.JSONObject

/** A published release of the app: its version (from the tag), its notes, and the signed APK attached to it. */
class Release(val version: Version, val tag: String, val apkUrl: String, val apkSize: Long, val notes: String = "")

object ReleaseJson {

    /**
     * From GitHub's `releases/latest` answer. Null when the release has no dotted version tag or no APK
     * asset; drafts and pre-releases never come from that endpoint. Only github.com download URLs are kept.
     */
    fun parse(json: String): Release? = try {
        val release = JSONObject(json)
        val tag = release.getString("tag_name")
        val version = Version.parse(tag)
        val assets = release.optJSONArray("assets")
        val apk = assets?.let { list -> (0 until list.length()).map(list::getJSONObject).firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) } }
        val url = apk?.optString("browser_download_url").orEmpty()
        if (version == null || apk == null || !url.startsWith("https://github.com/")) {
            null
        } else {
            Release(version, tag, url, apk.optLong("size"), ReleaseNotes.toPlainText(release.optString("body")))
        }
    } catch (e: JSONException) {
        null
    }
}

/** The release notes, written in Markdown on GitHub, reduced to plain text for a small card. */
object ReleaseNotes {
    private val BULLET = Regex("""^\s*[-*+]\s+""")
    private val HEADING = Regex("""^\s*#{1,6}\s+""")
    private val EMPHASIS = Regex("""\*\*|__|`""")
    private val LINK = Regex("""\[([^]]+)]\([^)]+\)""")

    fun toPlainText(markdown: String): String = markdown
        .replace("\r\n", "\n")
        .lines()
        .map { line ->
            line.replace(LINK, "$1")
                .replace(EMPHASIS, "")
                .replace(HEADING, "")
                .replace(BULLET, "• ")
                .trimEnd()
        }
        .joinToString("\n")
        .replace(Regex("""\n{3,}"""), "\n\n")
        .trim()
}
