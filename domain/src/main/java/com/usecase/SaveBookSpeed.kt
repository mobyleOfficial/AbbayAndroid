package com.usecase

import com.repository.LibraryRepository
import javax.inject.Inject

class SaveBookSpeed @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke(bookId: String, speed: Float) = repository.saveSpeed(bookId, speed)
}
