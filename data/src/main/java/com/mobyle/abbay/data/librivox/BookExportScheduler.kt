package com.mobyle.abbay.data.librivox

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class BookExportScheduler @Inject constructor(@ApplicationContext private val context: Context) {
    /** A second export of the same book waits for the first. */
    fun enqueue(bookId: Long, treeUri: String) {
        val request = OneTimeWorkRequestBuilder<BookExportWorker>()
            .setInputData(workDataOf(BookExportWorker.KEY_BOOK_ID to bookId, BookExportWorker.KEY_TREE_URI to treeUri))
            .addTag(TAG)
            .addTag(treeTag(treeUri))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(uniqueName(bookId), ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    fun cancel(bookId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(uniqueName(bookId))
    }

    fun cancelAll() {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
    }

    private fun uniqueName(bookId: Long) = "book-export-$bookId"

    companion object {
        private const val TAG = "book-export"

        /** Tags every export into one folder, so the last one to end gives the folder's permission back. */
        fun treeTag(treeUri: String) = "$TAG:$treeUri"
    }
}
