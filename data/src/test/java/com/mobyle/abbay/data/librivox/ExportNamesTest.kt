package com.mobyle.abbay.data.librivox

import org.junit.Assert.assertEquals
import org.junit.Test

class ExportNamesTest {
    @Test
    fun `the folder is named after the book, without characters storage refuses`() {
        assertEquals("Alice_ Through the Looking-Glass", ExportNames.folderName("Alice: Through the Looking-Glass", emptySet()))
    }

    @Test
    fun `a folder that already exists gets a number, whatever its case`() {
        assertEquals("Alice (3)", ExportNames.folderName("Alice", setOf("alice", "Alice (2)")))
    }

    @Test
    fun `a book without a usable title still gets a folder`() {
        assertEquals("Audiobook", ExportNames.folderName(" ... ", emptySet()))
    }

    @Test
    fun `a LibriVox file name is decoded from its URL and keeps its extension`() {
        assertEquals("alice 01+intro.mp3", ExportNames.fileName("alice%2001+intro.mp3", 0, isFromUrl = true, taken = emptySet()))
    }

    @Test
    fun `an Audiobookshelf file name is kept as the server has it`() {
        assertEquals("100% Done.m4b", ExportNames.fileName("100% Done.m4b", 0, isFromUrl = false, taken = emptySet()))
    }

    @Test
    fun `two tracks with the same name don't overwrite each other`() {
        assertEquals("Part 1 (2).mp3", ExportNames.fileName("Part 1.mp3", 1, isFromUrl = false, taken = setOf("Part 1.mp3")))
    }

    @Test
    fun `a track without a name is numbered after its place in the book`() {
        assertEquals("004", ExportNames.fileName("", 3, isFromUrl = false, taken = emptySet()))
    }
}
