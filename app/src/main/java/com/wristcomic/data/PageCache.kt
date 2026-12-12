package com.wristcomic.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class CachedPage(
    val bitmap: Bitmap,
    val imageBitmap: ImageBitmap,
    val width: Int,
    val height: Int
) {
    val aspectRatio: Float
        get() = if (height > 0) width.toFloat() / height.toFloat() else 0.70f
}

/**
 * Decodes pages on demand and keeps a small, byte-bounded cache.
 * Wear watches have little RAM and low-power CPUs, so limit concurrent decodes
 * and reuse a single ImageBitmap wrapper per cached page.
 */
object PageCache {
    private const val MAX_SAMPLE = 8
    const val MAX_TEXTURE_DIM = 4096

    // Keep at most 2 concurrent image decodes so watch UI/RenderThread always have free CPU cores.
    private val decodePermits = Semaphore(2, true)

    // Adapt cache budget to device heap (12 MB on low-RAM watches up to 36 MB on larger devices).
    private val maxCacheKb: Int = run {
        val maxHeapKb = (Runtime.getRuntime().maxMemory() / 1024L)
            .coerceIn(32L * 1024L, 512L * 1024L)
            .toInt()
        (maxHeapKb / 7).coerceIn(12 * 1024, 36 * 1024)
    }

    private val cache = object : LruCache<String, CachedPage>(maxCacheKb) {
        override fun sizeOf(key: String, value: CachedPage): Int {
            return (value.bitmap.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    private val keyLocks = ConcurrentHashMap<String, Any>()

    fun getCachedPage(comicId: String, page: Int, targetWidth: Int): CachedPage? {
        val entry = cache.get(cacheKey(comicId, page, targetWidth))
        return entry?.takeUnless { it.bitmap.isRecycled }
    }

    fun getCached(comicId: String, page: Int, targetWidth: Int): Bitmap? =
        getCachedPage(comicId, page, targetWidth)?.bitmap

    fun loadPage(source: ComicSource, comicId: String, page: Int, targetWidth: Int): CachedPage? {
        val key = cacheKey(comicId, page, targetWidth)
        cache.get(key)?.takeUnless { it.bitmap.isRecycled }?.let { return it }

        val lock = keyLocks.computeIfAbsent(key) { Any() }
        return try {
            synchronized(lock) {
                cache.get(key)?.takeUnless { it.bitmap.isRecycled }?.let { return it }
                decodePermits.acquire()
                val bitmap = try {
                    decode(source, page, targetWidth)
                } finally {
                    decodePermits.release()
                } ?: return null
                runCatching { bitmap.prepareToDraw() }
                val entry = CachedPage(
                    bitmap = bitmap,
                    imageBitmap = bitmap.asImageBitmap(),
                    width = bitmap.width,
                    height = bitmap.height
                )
                cache.put(key, entry)
                entry
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        } finally {
            keyLocks.remove(key, lock)
        }
    }

    fun load(source: ComicSource, comicId: String, page: Int, targetWidth: Int): Bitmap? =
        loadPage(source, comicId, page, targetWidth)?.bitmap

    fun evictComic(comicId: String) {
        val prefix = "$comicId#"
        cache.snapshot().keys
            .filter { it.startsWith(prefix) }
            .forEach { cache.remove(it) }
    }

    fun clear() {
        cache.evictAll()
    }

    private fun cacheKey(comicId: String, page: Int, targetWidth: Int): String =
        "$comicId#$page@$targetWidth"

    fun computeSampleSize(
        outWidth: Int,
        outHeight: Int,
        targetWidth: Int,
        maxDim: Int = MAX_TEXTURE_DIM
    ): Int {
        if (outWidth <= 0 || outHeight <= 0) return 1
        val safeTarget = targetWidth.coerceAtLeast(320)
        var sample = 1
        while (outWidth / (sample * 2) >= safeTarget && sample < MAX_SAMPLE) {
            sample *= 2
        }
        // Long-strip comics can exceed GL_MAX_TEXTURE_SIZE (often 4096 on Wear GPUs) even when narrow.
        while ((outWidth / sample > maxDim || outHeight / sample > maxDim) && sample < MAX_SAMPLE * 2) {
            sample *= 2
        }
        return sample
    }

    fun decodeSampled(
        bytes: ByteArray,
        targetWidth: Int,
        config: Bitmap.Config = Bitmap.Config.RGB_565
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, targetWidth)
            inPreferredConfig = config
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    fun decodeSampled(
        file: File,
        targetWidth: Int,
        config: Bitmap.Config = Bitmap.Config.RGB_565
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BufferedInputStream(FileInputStream(file), 16 * 1024).use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, targetWidth)
            inPreferredConfig = config
        }
        return BufferedInputStream(FileInputStream(file), 16 * 1024).use {
            BitmapFactory.decodeStream(it, null, options)
        }
    }

    /**
     * Scales an in-memory bitmap down to [targetWidth] and within [MAX_TEXTURE_DIM]
     * when significantly oversized, recycling the original.
     */
    fun downsampleAndRecycleIfNeeded(source: Bitmap, targetWidth: Int): Bitmap {
        val safeTarget = targetWidth.coerceAtLeast(320)
        val width = source.width
        val height = source.height
        if (width <= 0 || height <= 0) return source

        val needsWidthScale = width > (safeTarget * 1.5f)
        val needsDimClamp = width > MAX_TEXTURE_DIM || height > MAX_TEXTURE_DIM
        if (!needsWidthScale && !needsDimClamp) return source

        val widthScale = if (needsWidthScale) safeTarget.toFloat() / width.toFloat() else 1f
        val dimScale = min(
            MAX_TEXTURE_DIM.toFloat() / width.toFloat(),
            MAX_TEXTURE_DIM.toFloat() / height.toFloat()
        ).coerceAtMost(1f)
        val factor = min(widthScale, dimScale)
        if (factor >= 0.95f) return source

        val dstW = max(1, (width * factor).roundToInt())
        val dstH = max(1, (height * factor).roundToInt())
        val scaled = runCatching { Bitmap.createScaledBitmap(source, dstW, dstH, true) }.getOrNull()
            ?: return source
        if (scaled !== source) source.recycle()
        return scaled
    }

    private fun decode(source: ComicSource, page: Int, targetWidth: Int): Bitmap? {
        return try {
            val safeTarget = targetWidth.coerceAtLeast(320)
            source.decodeBitmap(page, safeTarget)?.let { return it }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            source.openPage(page).use { stream ->
                BufferedInputStream(stream, 16 * 1024).use { buffered ->
                    BitmapFactory.decodeStream(buffered, null, bounds)
                }
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val options = BitmapFactory.Options().apply {
                inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, safeTarget)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            source.openPage(page).use { stream ->
                BufferedInputStream(stream, 16 * 1024).use { buffered ->
                    BitmapFactory.decodeStream(buffered, null, options)
                }
            }
        } catch (throwable: Throwable) {
            // A corrupt page or a closed archive should not crash the reader.
            null
        }
    }
}
