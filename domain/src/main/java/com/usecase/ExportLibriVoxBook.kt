package com.usecase

import com.repository.LibriVoxRepository
import javax.inject.Inject

class ExportLibriVoxBook @Inject constructor(private val repository: LibriVoxRepository) {
    suspend operator fun invoke(bookId: String, folderUri: String) = repository.exportBook(bookId, folderUri)
}
