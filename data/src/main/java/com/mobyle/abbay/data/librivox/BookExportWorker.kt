package com.mobyle.abbay.data.librivox

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mobyle.abbay.data.R
import com.mobyle.abbay.data.audiobookshelf.AudiobookshelfUrls
import com.mobyle.abbay.data.database.dao.LibraryDao
import com.mobyle.abbay.data.database.entity.TrackEntity
import com.mobyle.abbay.data.storage.DocumentContentDataSource
import com.mobyle.abbay.data.storage.DocumentEntry
import com.mobyle.abbay.data.storage.DocumentTreeSource
import com.model.DataResult
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlin.coroutines.coroutineContext

/**
 * Copies a downloaded LibriVox or Audiobookshelf book into a new folder inside one the user picked. The app's own copy
 * stays; an export that fails or is cancelled takes its half-written folder away with it.
 */
@HiltWorker
class BookExportWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val dao: LibraryDao,
    private val tree: DocumentTreeSource,
    private val contentSource: DocumentContentDataSource,
) : CoroutineWorker(context, parameters) {
    private val resolver get() = applicationContext.contentResolver
    private var lastNotificationAt = 0L

    private class Source(val file: File, val name: String)

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val bookId = inputData.getLong(KEY_BOOK_ID, -1L)
        val treeUri = inputData.getString(KEY_TREE_URI) ?: return@withContext Result.failure()
        try {
            val details = dao.getBookWithDetails(bookId) ?: return@withContext Result.success()
            val title = details.book.title
            val sources = sourcesOf(details.tracks, isFromUrl = !AudiobookshelfUrls.isAudiobookshelf(details.book.librivoxId))
            val succeeded = if (sources == null) {
                false
            } else {
                createChannel()
                runCatching { setForeground(foregroundInfo(title, 0f)) }
                export(title, treeUri, sources)
            }
            notifyResult(title, succeeded)
            // Always a success, even when the export failed: a failure would fail every export queued after this one.
            Result.success()
        } finally {
            withContext(NonCancellable) { releaseIfLast(treeUri) }
        }
    }

    /** Every track's downloaded file, in listening order, or null when the book isn't fully downloaded. */
    private fun sourcesOf(tracks: List<TrackEntity>, isFromUrl: Boolean): List<Source>? {
        val taken = mutableSetOf<String>()
        return tracks.sortedBy { it.indexInBook }.mapIndexed { index, track ->
            val file = track.documentUri.takeIf(LibriVoxFiles::isLocal)?.let { Uri.parse(it).path }?.let(::File)
            if (file == null || !file.isFile) return null
            Source(file, ExportNames.fileName(track.fileName, index, isFromUrl, taken).also { taken += it })
        }
    }

    @Suppress("SwallowedException")
    private suspend fun export(title: String, treeUri: String, sources: List<Source>): Boolean {
        val parent = (tree.rootEntry(treeUri) as? DataResult.Success)?.value ?: return false
        val siblings = (tree.listChildren(treeUri, parent.documentId) as? DataResult.Success)?.value.orEmpty()
        val taken = siblings.mapTo(HashSet()) { it.name }
        val folder = runCatching {
            DocumentsContract.createDocument(
                resolver,
                Uri.parse(tree.documentUri(treeUri, parent.documentId)),
                DocumentEntry.DIRECTORY_MIME_TYPE,
                ExportNames.folderName(title, taken),
            )
        }.getOrNull() ?: return false
        return try {
            copyAll(title, folder, sources)
            true
        } catch (cancelled: CancellationException) {
            deleteQuietly(folder)
            throw cancelled
        } catch (@Suppress("TooGenericExceptionCaught") error: Exception) {
            deleteQuietly(folder)
            false
        }
    }

    private suspend fun copyAll(title: String, folder: Uri, sources: List<Source>) {
        val totalBytes = sources.sumOf { it.file.length() }.coerceAtLeast(1L)
        var copiedBytes = 0L
        sources.forEach { source ->
            val target = DocumentsContract.createDocument(resolver, folder, mimeTypeOf(source.name), source.name)
                ?: error("Cannot create ${source.name}")
            val output = resolver.openOutputStream(target, "w") ?: error("Cannot write ${source.name}")
            output.use { stream ->
                source.file.inputStream().use { input ->
                    copy(input, stream) { read ->
                        copiedBytes += read
                        updateNotification(title, copiedBytes.toFloat() / totalBytes)
                    }
                }
            }
        }
    }

    private fun deleteQuietly(uri: Uri) {
        runCatching { DocumentsContract.deleteDocument(resolver, uri) }
    }

    /** Gives the folder's permission back, unless the library reads from it or another export still writes to it. */
    private suspend fun releaseIfLast(treeUri: String) {
        if (dao.getRoots().any { it.treeUri == treeUri }) return
        val exports = WorkManager.getInstance(applicationContext).getWorkInfosByTagFlow(BookExportScheduler.treeTag(treeUri)).first()
        if (exports.none { it.id != id && !it.state.isFinished }) contentSource.releasePersistablePermission(treeUri)
    }

    private fun updateNotification(title: String, fraction: Float) {
        val now = System.currentTimeMillis()
        if (now - lastNotificationAt < NOTIFICATION_INTERVAL_MS) return
        lastNotificationAt = now
        runCatching { setForegroundAsync(foregroundInfo(title, fraction)) }
    }

    private fun foregroundInfo(title: String, fraction: Float): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle(applicationContext.getString(R.string.book_export_notification_title, title))
            .setProgress(PROGRESS_SCALE, (fraction * PROGRESS_SCALE).toInt(), false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .addAction(
                0,
                applicationContext.getString(R.string.librivox_notification_cancel),
                WorkManager.getInstance(applicationContext).createCancelPendingIntent(id),
            )
            .build()
        return ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    private fun notifyResult(title: String, succeeded: Boolean) {
        val manager = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        if (!manager.areNotificationsEnabled()) return
        createChannel()
        val text = if (succeeded) R.string.book_export_done else R.string.book_export_failed
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(if (succeeded) android.R.drawable.stat_sys_upload_done else android.R.drawable.stat_notify_error)
            .setContentTitle(applicationContext.getString(text, title))
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(RESULT_NOTIFICATION_ID, notification) }
    }

    private fun createChannel() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, applicationContext.getString(R.string.book_export_channel), NotificationManager.IMPORTANCE_LOW),
        )
    }

    companion object {
        const val KEY_BOOK_ID = "bookId"
        const val KEY_TREE_URI = "treeUri"
        private const val CHANNEL_ID = "book_exports"
        private const val NOTIFICATION_ID = 4_203
        private const val RESULT_NOTIFICATION_ID = 4_204
        private const val NOTIFICATION_INTERVAL_MS = 1_000L
        private const val PROGRESS_SCALE = 1_000
    }
}

private const val BUFFER_BYTES = 64 * 1024
private const val BINARY_MIME_TYPE = "application/octet-stream"

/** Copies [input] to [output], stopping as soon as the export is cancelled. */
private suspend fun copy(input: InputStream, output: OutputStream, onCopied: (bytes: Int) -> Unit) {
    val buffer = ByteArray(BUFFER_BYTES)
    while (true) {
        coroutineContext.ensureActive()
        val read = input.read(buffer)
        if (read < 0) return
        output.write(buffer, 0, read)
        onCopied(read)
    }
}

private fun mimeTypeOf(name: String): String =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: BINARY_MIME_TYPE
