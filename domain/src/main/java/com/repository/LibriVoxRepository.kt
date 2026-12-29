package com.repository

import com.model.DataResult
import com.model.LibriVoxBook
import com.model.LibriVoxDetails
import com.model.LibriVoxDownload
import com.model.NetworkStatus
import kotlinx.coroutines.flow.Flow

interface LibriVoxRepository {
    suspend fun popular(): DataResult<List<LibriVoxBook>>

    suspend fun search(query: String): DataResult<List<LibriVoxBook>>

    fun details(book: LibriVoxBook): Flow<DataResult<LibriVoxDetails>>

    fun observeLibraryBookIds(): Flow<Map<String, String>>

    fun observeDownloads(): Flow<Map<String, LibriVoxDownload>>

    suspend fun add(book: LibriVoxBook, allowsCellular: Boolean, download: Boolean = true): DataResult<String>

    suspend fun startDownload(bookId: String, allowsCellular: Boolean)

    suspend fun pauseDownload(bookId: String)

    suspend fun removeDownload(bookId: String)

    /** Copies the downloaded book into a new folder inside [folderUri], in the background; the app keeps its own copy. */
    suspend fun exportBook(bookId: String, folderUri: String): DataResult<Unit>

    suspend fun repairMissingFiles(bookId: String): Boolean

    fun networkStatus(): NetworkStatus
}
