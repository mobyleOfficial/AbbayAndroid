package com.mobyle.abbay.data.librivox

import java.net.URLDecoder

/** Names an exported book's folder and files after the book and its tracks, so they read well in any file manager. */
object ExportNames {
    private val forbidden = Regex("""[\/:*?"<>|\p{Cntrl}]""")
    private const val MAX_LENGTH = 120
    private const val FALLBACK_FOLDER = "Audiobook"

    fun folderName(title: String, taken: Set<String>): String = unique(clean(title).ifEmpty { FALLBACK_FOLDER }, taken)

    /** A track's name as it was published; one taken from a URL, as LibriVox's are, is decoded first. */
    fun fileName(trackFileName: String, index: Int, isFromUrl: Boolean, taken: Set<String>): String {
        val name = if (isFromUrl) decoded(trackFileName) else trackFileName
        return unique(clean(name).ifEmpty { "%03d".format(index + 1) }, taken)
    }

    // A '+' in a URL path is a plus sign, not a space.
    private fun decoded(urlSegment: String) =
        runCatching { URLDecoder.decode(urlSegment.replace("+", "%2B"), Charsets.UTF_8.name()) }.getOrDefault(urlSegment)

    private fun clean(name: String) = name.replace(forbidden, "_").trim().trimStart('.').take(MAX_LENGTH).trim()

    /** "Name (2).mp3" next to an existing "Name.mp3"; names are compared ignoring case, as most storage does. */
    private fun unique(name: String, taken: Set<String>): String {
        val lowerTaken = taken.mapTo(HashSet()) { it.lowercase() }
        if (name.lowercase() !in lowerTaken) return name
        val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        val base = name.substring(0, dot)
        val extension = name.substring(dot)
        return generateSequence(2) { it + 1 }.map { "$base ($it)$extension" }.first { it.lowercase() !in lowerTaken }
    }
}
