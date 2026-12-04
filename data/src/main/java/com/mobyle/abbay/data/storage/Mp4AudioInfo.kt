package com.mobyle.abbay.data.storage

import com.mobyle.abbay.data.chapters.ByteSource
import com.mobyle.abbay.data.chapters.Bytes
import com.mobyle.abbay.data.chapters.Mp4Boxes
import com.mobyle.abbay.data.chapters.Mp4Boxes.Box

/**
 * Reads duration, audio presence and iTunes tags of an MP4/M4B straight from the moov headers.
 *
 * Media3's Mp4Extractor builds per-sample tables for every track before it reports a duration, which
 * runs out of heap on audiobooks that are many hours long. Only header boxes are read here, and the
 * sample tables (stbl) are never touched.
 */
internal object Mp4AudioInfo {
    private const val HANDLER_TYPE_OFFSET = 8
    private const val VERSION_0_TIMESCALE_OFFSET = 4 + 4 + 4
    private const val VERSION_1_TIMESCALE_OFFSET = 4 + 8 + 8
    private const val VERSION_0_DURATION_SIZE = 4
    private const val VERSION_1_DURATION_SIZE = 8
    private const val UNKNOWN_DURATION_32 = 0xFFFFFFFFL
    private const val UNKNOWN_DURATION_64 = -1L
    private const val MILLISECONDS_PER_SECOND = 1_000L
    private const val DATA_HEADER_SIZE = 8
    private const val DATA_TYPE_UTF8 = 1
    private const val TRACK_NUMBER_OFFSET = DATA_HEADER_SIZE + 2
    private const val FULL_BOX_HEADER = 4
    private const val FOUR_CC_SIZE = 4
    private const val TIMESCALE_SIZE = 4
    private const val TRACK_NUMBER_SIZE = 2
    private const val DATA_TYPE_OFFSET = 1

    private val textTags = mapOf(
        "©alb" to "TALB",
        "aART" to "TPE2",
        "©ART" to "TPE1",
        "©wrt" to "TCOM",
        "©nam" to "TIT2",
    )

    fun read(source: ByteSource): ExtractorAudioProbe.Result {
        val moov = Mp4Boxes.topLevel(source).firstOrNull { it.type == "moov" }
            ?: return ExtractorAudioProbe.Result(durationMs = 0, hasAudio = false, tags = emptyMap())
        val audioTrack = Mp4Boxes.children(source, moov)
            .filter { it.type == "trak" }
            .firstOrNull { handlerType(source, it) == "soun" }
        val durationMs = audioTrack?.let { Mp4Boxes.child(source, it, "mdia", "mdhd") }?.let { durationMs(source, it) }
            ?: Mp4Boxes.child(source, moov, "mvhd")?.let { durationMs(source, it) }
            ?: 0L
        return ExtractorAudioProbe.Result(durationMs, hasAudio = audioTrack != null, tags = tags(source, moov))
    }

    private fun handlerType(source: ByteSource, track: Box): String? {
        val data = Mp4Boxes.child(source, track, "mdia", "hdlr")?.let { Mp4Boxes.content(source, it) } ?: return null
        return if (data.size >= HANDLER_TYPE_OFFSET + FOUR_CC_SIZE) Bytes.ascii(data, HANDLER_TYPE_OFFSET, FOUR_CC_SIZE) else null
    }

    /** mdhd and mvhd share the layout: version/flags, creation, modification, timescale, duration. */
    private fun durationMs(source: ByteSource, box: Box): Long? {
        val data = Mp4Boxes.content(source, box)
        val isVersion1 = data.isNotEmpty() && Bytes.u8(data, 0) == 1
        val timescaleOffset = if (isVersion1) VERSION_1_TIMESCALE_OFFSET else VERSION_0_TIMESCALE_OFFSET
        val durationOffset = timescaleOffset + TIMESCALE_SIZE
        val durationSize = if (isVersion1) VERSION_1_DURATION_SIZE else VERSION_0_DURATION_SIZE
        if (data.size < durationOffset + durationSize) return null

        val timescale = Bytes.u32(data, timescaleOffset)
        val duration = if (isVersion1) {
            Bytes.u64(data, durationOffset).takeIf { it != UNKNOWN_DURATION_64 }
        } else {
            Bytes.u32(data, durationOffset).takeIf { it != UNKNOWN_DURATION_32 }
        }
        return duration?.takeIf { it > 0 && timescale > 0 }?.let { scaledToMs(it, timescale) }
    }

    private fun scaledToMs(duration: Long, timescale: Long): Long =
        duration / timescale * MILLISECONDS_PER_SECOND + duration % timescale * MILLISECONDS_PER_SECOND / timescale

    private fun tags(source: ByteSource, moov: Box): Map<String, String> {
        val meta = Mp4Boxes.child(source, moov, "udta", "meta") ?: return emptyMap()
        val ilst = metaChildren(source, meta).firstOrNull { it.type == "ilst" } ?: return emptyMap()
        val tags = mutableMapOf<String, String>()
        Mp4Boxes.children(source, ilst).forEach { item ->
            val data = Mp4Boxes.child(source, item, "data")?.let { Mp4Boxes.content(source, it) } ?: return@forEach
            when (item.type) {
                in textTags -> text(data)?.let { tags.putIfAbsent(textTags.getValue(item.type), it) }
                "trkn" -> trackNumber(data)?.let { tags.putIfAbsent("TRCK", it.toString()) }
            }
        }
        return tags
    }

    /** ISO meta is a full box, but QuickTime files write it without the version/flags word. */
    private fun metaChildren(source: ByteSource, meta: Box): List<Box> {
        val head = source.read(meta.contentStart, DATA_HEADER_SIZE)
        val isQuickTimeStyle = head.size == DATA_HEADER_SIZE && Bytes.ascii(head, FOUR_CC_SIZE, FOUR_CC_SIZE) == "hdlr"
        val from = if (isQuickTimeStyle) meta.contentStart else meta.contentStart + FULL_BOX_HEADER
        return Mp4Boxes.children(source, from, meta.end)
    }

    private fun text(data: ByteArray): String? {
        if (data.size <= DATA_HEADER_SIZE || Bytes.u24(data, DATA_TYPE_OFFSET) != DATA_TYPE_UTF8) return null
        return String(data, DATA_HEADER_SIZE, data.size - DATA_HEADER_SIZE, Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
    }

    private fun trackNumber(data: ByteArray): Int? =
        if (data.size >= TRACK_NUMBER_OFFSET + TRACK_NUMBER_SIZE) Bytes.u16(data, TRACK_NUMBER_OFFSET).takeIf { it > 0 } else null
}
