package com.mobyle.abbay.data.storage

import com.mobyle.abbay.data.chapters.ByteArraySource
import com.mobyle.abbay.data.chapters.SyntheticFiles.box
import com.mobyle.abbay.data.chapters.SyntheticFiles.concat
import com.mobyle.abbay.data.chapters.SyntheticFiles.fullBox
import com.mobyle.abbay.data.chapters.SyntheticFiles.u16
import com.mobyle.abbay.data.chapters.SyntheticFiles.u32
import com.mobyle.abbay.data.chapters.SyntheticFiles.u64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Mp4AudioInfoTest {
    private val ftyp = box("ftyp", "M4B ".toByteArray(), u32(0))

    private fun handler(type: String) = fullBox("hdlr", 0, u32(0), type.toByteArray(), ByteArray(12), byteArrayOf(0))

    private fun mdhdV0(timescale: Long, duration: Long) = fullBox("mdhd", 0, u32(0), u32(0), u32(timescale), u32(duration), ByteArray(4))

    private fun mdhdV1(timescale: Long, duration: Long) = fullBox("mdhd", 1, u64(0), u64(0), u32(timescale), u64(duration), ByteArray(4))

    private fun mvhd(timescale: Long, duration: Long) = fullBox("mvhd", 0, u32(0), u32(0), u32(timescale), u32(duration), ByteArray(80))

    private fun track(handlerType: String, mdhd: ByteArray, vararg minf: ByteArray) =
        box("trak", box("mdia", mdhd, handler(handlerType), box("minf", *minf)))

    /** Item types like "©alb" are four Latin-1 bytes, which box() would write as UTF-8. */
    private fun textItem(type: String, value: String): ByteArray {
        val body = box("data", u32(1), u32(0), value.toByteArray())
        return concat(u32(8L + body.size), type.toByteArray(Charsets.ISO_8859_1), body)
    }

    private fun trackNumberItem(number: Int, total: Int) =
        box("trkn", box("data", u32(0), u32(0), u16(0), u16(number), u16(total), u16(0)))

    private fun read(vararg boxes: ByteArray) = Mp4AudioInfo.read(ByteArraySource(concat(*boxes)))

    @Test
    fun `a long audiobook gets its duration without expanding a sample table of millions of entries`() {
        val thirtyHours = 30L * 60 * 60
        val sampleCount = 5_000_000L
        val hugeButEmptySampleTable = box(
            "stbl",
            fullBox("stts", 0, u32(1), u32(sampleCount), u32(1_024)),
            fullBox("stsz", 0, u32(0), u32(sampleCount)),
        )
        val moov = box("moov", mvhd(1_000, 0), track("soun", mdhdV0(22_050, thirtyHours * 22_050), hugeButEmptySampleTable))

        val result = read(ftyp, box("mdat", ByteArray(64)), moov)

        assertTrue(result.hasAudio)
        assertEquals(thirtyHours * 1_000, result.durationMs)
    }

    @Test
    fun `a version 1 media header with a 64-bit duration is read`() {
        val result = read(ftyp, box("moov", track("soun", mdhdV1(48_000, 48_000L * 100_000 + 24_000))))

        assertEquals(100_000_500L, result.durationMs)
    }

    @Test
    fun `the movie header is used when the audio track has no duration`() {
        val result = read(ftyp, box("moov", mvhd(600, 600L * 90), track("soun", mdhdV0(44_100, 0xFFFFFFFFL))))

        assertEquals(90_000L, result.durationMs)
    }

    @Test
    fun `the duration comes from the audio track, not a chapter text track`() {
        val moov = box("moov", track("text", mdhdV0(1_000, 5_000)), track("soun", mdhdV0(1_000, 7_000)))

        assertEquals(7_000L, read(ftyp, moov).durationMs)
    }

    @Test
    fun `a file with only video or no moov has no audio`() {
        assertFalse(read(ftyp, box("moov", track("vide", mdhdV0(1_000, 5_000)))).hasAudio)
        assertFalse(read(ftyp, box("mdat", ByteArray(16))).hasAudio)
    }

    @Test
    fun `itunes tags are read from an iso meta box and a quicktime style one`() {
        val ilst = box(
            "ilst",
            textItem("©alb", "Probe Album"),
            textItem("aART", "Album Artist"),
            textItem("©ART", "Probe Artist"),
            textItem("©wrt", "Narrator"),
            textItem("©nam", "Title"),
            trackNumberItem(3, 12),
            box("covr", box("data", u32(13), u32(0), ByteArray(32))),
        )
        val expected = mapOf(
            "TALB" to "Probe Album",
            "TPE2" to "Album Artist",
            "TPE1" to "Probe Artist",
            "TCOM" to "Narrator",
            "TIT2" to "Title",
            "TRCK" to "3",
        )
        val isoMeta = fullBox("meta", 0, handler("mdir"), ilst)
        val quickTimeMeta = box("meta", handler("mdir"), ilst)
        val audio = track("soun", mdhdV0(1_000, 1_000))

        assertEquals(expected, read(ftyp, box("moov", audio, box("udta", isoMeta))).tags)
        assertEquals(expected, read(ftyp, box("moov", audio, box("udta", quickTimeMeta))).tags)
    }
}
