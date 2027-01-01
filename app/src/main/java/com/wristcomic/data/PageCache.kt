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

    fun getCachedPage(
        comicId: String,
        page: Int,
        targetWidth: Int,
        cropMargins: Boolean = false
    ): CachedPage? {
        val entry = cache.get(cacheKey(comicId, page, targetWidth, cropMargins))
        return entry?.takeUnless { it.bitmap.isRecycled }
    }

    fun getCached(comicId: String, page: Int, targetWidth: Int): Bitmap? =
        getCachedPage(comicId, page, targetWidth)?.bitmap

    fun loadPage(
        source: ComicSource,
        comicId: String,
        page: Int,
        targetWidth: Int,
        cropMargins: Boolean = false
    ): CachedPage? {
        val key = cacheKey(comicId, page, targetWidth, cropMargins)
        cache.get(key)?.takeUnless { it.bitmap.isRecycled }?.let { return it }

        val lock = keyLocks.computeIfAbsent(key) { Any() }
        return try {
            synchronized(lock) {
                cache.get(key)?.takeUnless { it.bitmap.isRecycled }?.let { return it }
                decodePermits.acquire()
                val rawBitmap = try {
                    decode(source, page, targetWidth)
                } finally {
                    decodePermits.release()
                } ?: return null
                val bitmap = if (cropMargins) cropUniformMargins(rawBitmap) else rawBitmap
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

    private fun cacheKey(
        comicId: String,
        page: Int,
        targetWidth: Int,
        cropMargins: Boolean = false
    ): String = if (cropMargins) "$comicId#$page@$targetWidth:crop" else "$comicId#$page@$targetWidth"

    /**
     * Fast strided scan that trims uniform white or black page borders to maximize
     * usable comic area on small circular Wear OS screens.
     */
    private fun cropUniformMargins(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w < 120 || h < 120) return source

        fun isUniformBorderPixel(px: Int): Boolean {
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val luma = (r * 299 + g * 587 + b * 114) / 1000
            val spread = maxOf(r, g, b) - minOf(r, g, b)
            return spread <= 22 && (luma >= 238 || luma <= 18)
        }

        val stepX = (w / 48).coerceAtLeast(2)
        val stepY = (h / 48).coerceAtLeast(2)
        val maxCropX = (w * 0.24f).toInt()
        val maxCropY = (h * 0.22f).toInt()

        fun rowIsBorder(y: Int): Boolean {
            var nonBorder = 0
            var total = 0
            var x = 0
            while (x < w) {
                total++
                if (!isUniformBorderPixel(source.getPixel(x, y))) {
                    nonBorder++
                    if (nonBorder > 1) return false
                }
                x += stepX
            }
            return total > 0
        }

        fun colIsBorder(x: Int, topY: Int, bottomY: Int): Boolean {
            var nonBorder = 0
            var total = 0
            var y = topY
            while (y <= bottomY) {
                total++
                if (!isUniformBorderPixel(source.getPixel(x, y))) {
                    nonBorder++
                    if (nonBorder > 1) return false
                }
                y += stepY
            }
            return total > 0
        }

        var top = 0
        while (top < maxCropY && rowIsBorder(top)) top += 2
        var bottom = h - 1
        while (bottom > h - 1 - maxCropY && bottom > top + 80 && rowIsBorder(bottom)) bottom -= 2
        var left = 0
        while (left < maxCropX && colIsBorder(left, top, bottom)) left += 2
        var right = w - 1
        while (right > w - 1 - maxCropX && right > left + 80 && colIsBorder(right, top, bottom)) right -= 2

        val pad = 3
        val cropLeft = (left - pad).coerceAtLeast(0)
        val cropTop = (top - pad).coerceAtLeast(0)
        val cropRight = (right + pad).coerceAtMost(w - 1)
        val cropBottom = (bottom + pad).coerceAtMost(h - 1)
        val cropW = cropRight - cropLeft + 1
        val cropH = cropBottom - cropTop + 1

        val trimmedEnough = (w - cropW) > w * 0.035f || (h - cropH) > h * 0.035f
        if (!trimmedEnough || cropW < w * 0.52f || cropH < h * 0.52f) {
            return source
        }

        val cropped = runCatching {
            Bitmap.createBitmap(source, cropLeft, cropTop, cropW, cropH)
        }.getOrNull() ?: return source
        if (cropped !== source) source.recycle()
        return cropped
    }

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
