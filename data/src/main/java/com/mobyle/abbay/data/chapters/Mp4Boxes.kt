package com.mobyle.abbay.data.chapters

/**
 * Walks ISO-BMFF boxes by reading only their headers, so a box is never loaded unless asked for.
 */
internal object Mp4Boxes {
    private const val BOX_HEADER = 8
    private const val LARGE_BOX_HEADER = 16
    private const val MAX_LEAF_BOX = 4 * 1024 * 1024

    data class Box(val type: String, val start: Long, val headerSize: Int, val size: Long) {
        val contentStart get() = start + headerSize
        val end get() = start + size
    }

    fun topLevel(source: ByteSource): List<Box> = children(source, 0, source.size)

    fun children(source: ByteSource, parent: Box): List<Box> = children(source, parent.contentStart, parent.end)

    fun children(source: ByteSource, from: Long, until: Long): List<Box> {
        val boxes = mutableListOf<Box>()
        var position = from
        while (position + BOX_HEADER <= until) {
            val header = source.read(position, LARGE_BOX_HEADER)
            if (header.size < BOX_HEADER) break
            var size = Bytes.u32(header, 0)
            var headerSize = BOX_HEADER
            if (size == 1L && header.size >= LARGE_BOX_HEADER) {
                size = Bytes.u64(header, 8)
                headerSize = LARGE_BOX_HEADER
            } else if (size == 0L) {
                size = until - position
            }
            if (size < headerSize || position + size > until) break
            boxes += Box(String(header, 4, 4, Charsets.ISO_8859_1), position, headerSize, size)
            position += size
        }
        return boxes
    }

    fun child(source: ByteSource, parent: Box, vararg path: String): Box? {
        var current: Box = parent
        path.forEach { type ->
            current = children(source, current).firstOrNull { it.type == type } ?: return null
        }
        return current
    }

    /** The box's payload, or empty when it is bigger than any metadata box should be. */
    fun content(source: ByteSource, box: Box): ByteArray =
        if (box.size - box.headerSize > MAX_LEAF_BOX) ByteArray(0) else source.read(box.contentStart, (box.size - box.headerSize).toInt())
}
