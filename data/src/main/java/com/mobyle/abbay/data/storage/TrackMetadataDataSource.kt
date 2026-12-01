package com.mobyle.abbay.data.storage

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.model.DataError
import com.model.DataResult
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.FileInputStream
import javax.inject.Inject

class TrackMetadataDataSource @Inject constructor(@ApplicationContext private val context: Context) {
    fun read(documentUri: String): DataResult<TrackMetadata> {
        val platformResult = readWithRetriever(documentUri)
        val platformMetadata = (platformResult as? DataResult.Success)?.value
        val isAccessLost = (platformResult as? DataResult.Failure)?.error == DataError.ACCESS_LOST
        if (isAccessLost || (platformMetadata?.hasAudio == true && platformMetadata.durationMs > 0)) return platformResult

        return when (val probeResult = readWithExtractors(documentUri)) {
            is DataResult.Success ->
                probeResult.value
                    ?.takeIf { it.hasAudio }
                    ?.let { DataResult.Success(platformMetadata.mergedWith(it)) }
                    ?: platformResult
            is DataResult.Failure -> platformResult
        }
    }

    /**
     * An extractor can allocate tables sized by the file's sample count; one oversized file must
     * fall back to the platform result instead of crashing every library scan that reaches it.
     */
    @Suppress("SwallowedException")
    private fun readWithExtractors(documentUri: String): DataResult<ExtractorAudioProbe.Result?> = try {
        guardedIo {
            context.contentResolver.openFileDescriptor(Uri.parse(documentUri), "r")?.use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { stream -> ExtractorAudioProbe.probe(stream.channel) }
            }
        }
    } catch (outOfMemory: OutOfMemoryError) {
        DataResult.Failure(DataError.UNREADABLE)
    }

    private fun TrackMetadata?.mergedWith(probe: ExtractorAudioProbe.Result) = TrackMetadata(
        durationMs = this?.durationMs?.takeIf { it > 0 } ?: probe.durationMs,
        hasAudio = true,
        album = this?.album ?: probe.tags["TALB"],
        albumArtist = this?.albumArtist ?: probe.tags["TPE2"],
        artist = this?.artist ?: probe.tags["TPE1"],
        composer = this?.composer ?: probe.tags["TCOM"],
        title = this?.title ?: probe.tags["TIT2"],
        trackNumber = this?.trackNumber ?: probe.tags["TRCK"]?.substringBefore('/')?.trim()?.toIntOrNull(),
    )

    private fun readWithRetriever(documentUri: String): DataResult<TrackMetadata> = withRetriever(documentUri) { retriever ->
        TrackMetadata(
            durationMs = retriever.value(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
            hasAudio = retriever.value(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes",
            album = retriever.value(MediaMetadataRetriever.METADATA_KEY_ALBUM),
            albumArtist = retriever.value(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
            artist = retriever.value(MediaMetadataRetriever.METADATA_KEY_ARTIST),
            composer = retriever.value(MediaMetadataRetriever.METADATA_KEY_COMPOSER),
            title = retriever.value(MediaMetadataRetriever.METADATA_KEY_TITLE),
            trackNumber = retriever.value(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                ?.substringBefore('/')?.trim()?.toIntOrNull(),
        )
    }

    fun readExactMp3Duration(documentUri: String): DataResult<Long?> = guardedIo {
        val uri = Uri.parse(documentUri)
        val needsFullScan = context.contentResolver.openInputStream(uri)?.use(Mp3Duration::needsFullScan) ?: return@guardedIo null
        if (!needsFullScan) return@guardedIo null

        val length = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        context.contentResolver.openInputStream(uri)?.use { stream -> Mp3Duration.scan(stream.buffered(), length) }
    }

    fun readEmbeddedPicture(documentUri: String): DataResult<ByteArray?> =
        withRetriever(documentUri) { retriever -> retriever.embeddedPicture }

    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    private inline fun <T> guardedIo(block: () -> T): DataResult<T> = try {
        DataResult.Success(block())
    } catch (securityException: SecurityException) {
        DataResult.Failure(DataError.ACCESS_LOST)
    } catch (exception: Exception) {
        DataResult.Failure(DataError.UNREADABLE)
    }

    private fun MediaMetadataRetriever.value(key: Int): String? = extractMetadata(key)?.trim()?.takeIf { it.isNotEmpty() }

    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    private inline fun <T> withRetriever(documentUri: String, block: (MediaMetadataRetriever) -> T): DataResult<T> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(documentUri))
            DataResult.Success(block(retriever))
        } catch (securityException: SecurityException) {
            DataResult.Failure(DataError.ACCESS_LOST)
        } catch (exception: Exception) {
            DataResult.Failure(DataError.UNREADABLE)
        } finally {
            runCatching { retriever.release() }
        }
    }
}
