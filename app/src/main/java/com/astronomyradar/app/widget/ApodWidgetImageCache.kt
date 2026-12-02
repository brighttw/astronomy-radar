package com.astronomyradar.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import com.astronomyradar.app.data.remote.HttpClientProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * Downloads, downscales, disk-caches, and optionally night-vision-tints APOD images
 * so they stay well below Android RemoteViews Binder/memory limits (~1 MB).
 */
object ApodWidgetImageCache {
    private const val CACHE_DIR_NAME = "apod_widget"
    private const val IMAGE_FILE_NAME = "apod_latest.jpg"
    private const val TEMP_FILE_NAME = "apod_latest.tmp"
    private const val URL_FILE_NAME = "apod_latest.url"
    internal const val MAX_WIDGET_IMAGE_DIMENSION_PX = 640
    private const val JPEG_QUALITY = 85
    private const val FETCH_TIMEOUT_MS = 8_000L

    internal fun calculateInSampleSize(srcWidth: Int, srcHeight: Int, maxDimensionPx: Int): Int {
        if (srcWidth <= 0 || srcHeight <= 0 || maxDimensionPx <= 0) return 1
        val longest = max(srcWidth, srcHeight)
        var sampleSize = 1
        while (longest / (sampleSize * 2) >= maxDimensionPx) {
            sampleSize *= 2
        }
        return sampleSize
    }

    internal fun computeTargetDimensions(
        srcWidth: Int,
        srcHeight: Int,
        maxDimensionPx: Int
    ): Pair<Int, Int> {
        if (srcWidth <= 0 || srcHeight <= 0 || maxDimensionPx <= 0) {
            return srcWidth.coerceAtLeast(1) to srcHeight.coerceAtLeast(1)
        }
        val longest = max(srcWidth, srcHeight)
        if (longest <= maxDimensionPx) return srcWidth to srcHeight
        val ratio = maxDimensionPx.toFloat() / longest.toFloat()
        val targetW = (srcWidth * ratio).toInt().coerceAtLeast(1)
        val targetH = (srcHeight * ratio).toInt().coerceAtLeast(1)
        return targetW to targetH
    }

    internal fun isCacheHit(cachedUrl: String?, requestedUrl: String): Boolean {
        return requestedUrl.isNotBlank() && cachedUrl == requestedUrl
    }

    private fun cacheDir(context: Context): File {
        return File(context.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
    }

    private fun hasValidCache(context: Context, imageUrl: String): Boolean {
        val dir = cacheDir(context)
        val urlFile = File(dir, URL_FILE_NAME)
        val imageFile = File(dir, IMAGE_FILE_NAME)
        if (!urlFile.exists() || !imageFile.exists() || imageFile.length() <= 0L) return false
        val cachedUrl = runCatching { urlFile.readText().trim() }.getOrNull()
        return isCacheHit(cachedUrl, imageUrl)
    }

    suspend fun prefetchIfNeeded(context: Context, imageUrl: String): Boolean =
        withContext(Dispatchers.IO) {
            if (imageUrl.isBlank()) return@withContext false
            if (hasValidCache(context, imageUrl)) return@withContext true

            runCatching {
                val request = Request.Builder()
                    .url(imageUrl)
                    .header("User-Agent", "AstronomyRadar/1.0 (Android)")
                    .build()

                val bytes = HttpClientProvider.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@runCatching false
                    response.body?.bytes() ?: return@runCatching false
                }

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching false

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(
                        bounds.outWidth,
                        bounds.outHeight,
                        MAX_WIDGET_IMAGE_DIMENSION_PX
                    )
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                    ?: return@runCatching false

                val (targetW, targetH) = computeTargetDimensions(
                    decoded.width,
                    decoded.height,
                    MAX_WIDGET_IMAGE_DIMENSION_PX
                )
                val scaled = if (targetW != decoded.width || targetH != decoded.height) {
                    Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
                } else {
                    decoded
                }

                val dir = cacheDir(context)
                val tempFile = File(dir, TEMP_FILE_NAME)
                val imageFile = File(dir, IMAGE_FILE_NAME)
                val urlFile = File(dir, URL_FILE_NAME)

                FileOutputStream(tempFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
                }
                if (scaled !== decoded) decoded.recycle()
                scaled.recycle()

                if (imageFile.exists()) imageFile.delete()
                if (!tempFile.renameTo(imageFile)) {
                    tempFile.copyTo(imageFile, overwrite = true)
                    tempFile.delete()
                }
                urlFile.writeText(imageUrl)
                true
            }.getOrDefault(false)
        }

    suspend fun loadBitmapForWidget(
        context: Context,
        imageUrl: String,
        nightVision: Boolean,
        allowNetworkFetch: Boolean = true
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (imageUrl.isBlank()) return@withContext null

        if (!hasValidCache(context, imageUrl) && allowNetworkFetch) {
            withTimeoutOrNull(FETCH_TIMEOUT_MS) {
                prefetchIfNeeded(context, imageUrl)
            }
        }
        if (!hasValidCache(context, imageUrl)) return@withContext null

        runCatching {
            val imageFile = File(cacheDir(context), IMAGE_FILE_NAME)
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bitmap = BitmapFactory.decodeFile(imageFile.absolutePath, opts)
                ?: return@runCatching null

            if (nightVision) {
                val filtered = applyNightVisionFilter(bitmap)
                bitmap.recycle()
                filtered
            } else {
                bitmap
            }
        }.getOrNull()
    }

    private fun applyNightVisionFilter(source: Bitmap): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.RGB_565)
        val canvas = Canvas(output)
        val matrix = ColorMatrix(
            floatArrayOf(
                0.25f, 0.45f, 0.08f, 0f, 0f,
                0.00f, 0.02f, 0.00f, 0f, 0f,
                0.00f, 0.00f, 0.02f, 0f, 0f,
                0.00f, 0.00f, 0.00f, 1f, 0f
            )
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }
}
