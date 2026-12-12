package com.wristcomic.data

import android.content.Context
import android.graphics.Bitmap
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipFile

interface ComicSource : Closeable {
    val pageCount: Int
    fun openPage(index: Int): InputStream

    /**
     * Optional fast-path for sources that decode/unscramble in memory (e.g. online pages),
     * avoiding redundant re-encoding into an InputStream just for PageCache to decode again.
     */
    fun decodeBitmap(index: Int, targetWidth: Int): Bitmap? = null
}

internal val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif")

internal fun isImageName(name: String): Boolean {
    val fileName = name.substringAfterLast('/')
    if (fileName.startsWith(".")) return false
    if (name.startsWith("__MACOSX")) return false
    return fileName.substringAfterLast('.', "").lowercase(Locale.ROOT) in IMAGE_EXTENSIONS
}

/**
 * Sorts "page2.png" before "page10.png" instead of lexicographically.
 * This matters for almost every comic archive.
 */
internal fun naturalCompare(a: String, b: String): Int {
    var i = 0
    var j = 0
    while (i < a.length && j < b.length) {
        val ca = a[i]
        val cb = b[j]
        if (ca.isDigit() && cb.isDigit()) {
            var startA = i
            var startB = j
            while (startA < a.length && a[startA] == '0') startA++
            while (startB < b.length && b[startB] == '0') startB++
            var endA = startA
            var endB = startB
            while (endA < a.length && a[endA].isDigit()) endA++
            while (endB < b.length && b[endB].isDigit()) endB++
            val lengthA = endA - startA
            val lengthB = endB - startB
            if (lengthA != lengthB) return lengthA - lengthB
            for (k in 0 until lengthA) {
                val cmp = a[startA + k].compareTo(b[startB + k])
                if (cmp != 0) return cmp
            }
            i = endA
            j = endB
        } else {
            val charCompare = ca.lowercaseChar().compareTo(cb.lowercaseChar())
            if (charCompare != 0) return charCompare
            i++
            j++
        }
    }
    return (a.length - i) - (b.length - j)
}

class ArchiveComicSource(file: File) : ComicSource {
    private val zip = ZipFile(file)
    private val entries = zip.entries().asSequence()
        .filter { !it.isDirectory && isImageName(it.name) }
        .sortedWith(Comparator { left, right -> naturalCompare(left.name, right.name) })
        .toList()

    override val pageCount: Int get() = entries.size

    override fun openPage(index: Int): InputStream {
        require(index in entries.indices) { "Page $index is outside 0..${entries.lastIndex}" }
        return zip.getInputStream(entries[index])
    }

    override fun close() {
        zip.close()
    }
}

class FolderComicSource(dir: File) : ComicSource {
    private val files = dir.listFiles { file -> file.isFile && isImageName(file.name) }
        ?.sortedWith(Comparator { left, right -> naturalCompare(left.name, right.name) })
        .orEmpty()

    override val pageCount: Int get() = files.size

    override fun openPage(index: Int): InputStream {
        require(index in files.indices) { "Page $index is outside 0..${files.lastIndex}" }
        return files[index].inputStream()
    }

    override fun close() = Unit
}

class AssetsComicSource(
    private val context: Context,
    private val directory: String = "demo"
) : ComicSource {
    private val names = context.assets.list(directory)
        ?.filter { isImageName(it) }
        ?.sortedWith(Comparator { left, right -> naturalCompare(left, right) })
        .orEmpty()

    override val pageCount: Int get() = names.size

    override fun openPage(index: Int): InputStream {
        require(index in names.indices) { "Page $index is outside 0..${names.lastIndex}" }
        return context.assets.open("$directory/${names[index]}")
    }

    override fun close() = Unit
}