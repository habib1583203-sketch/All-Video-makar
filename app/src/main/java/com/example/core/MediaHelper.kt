package com.example.core

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class PreparedMediaPayload(
    val displayName: String,
    val isVideo: Boolean,
    val durationMs: Long,
    val sizeBytes: Long,
    val frames: List<Bitmap>,
    val mimeType: String,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val encodedPayloadBytes: Long = 0L
)

object MediaHelper {
    private const val MAX_IMAGE_DIMENSION = 768
    private const val MAX_VIDEO_FRAME_DIMENSION = 640
    private const val MAX_VIDEO_FRAMES = 3
    private const val MAX_TOTAL_INLINE_BYTES = 4L * 1024L * 1024L
    private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "mkv", "webm", "3gp", "m4v", "avi", "mpeg", "mpg")

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    suspend fun inspectMediaMeta(context: Context, uri: Uri): Triple<String, Boolean, Long> =
        withContext(Dispatchers.IO) {
            val mimeType = context.contentResolver.getType(uri).orEmpty()
            var isVideo = mimeType.startsWith("video/")
            var displayName = if (isVideo) "Selected video" else "Selected photo"
            var sizeBytes = 0L

            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let {
                                displayName = it
                            }
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }
            }

            if (!isVideo) {
                val ext = displayName.substringAfterLast('.', "").lowercase()
                val uriStr = uri.toString().lowercase()
                isVideo = ext in VIDEO_EXTENSIONS ||
                    uriStr.contains("/video/") ||
                    mimeType.contains("video")
                if (isVideo && displayName == "Selected photo") {
                    displayName = "Selected video"
                }
            }

            Triple(displayName, isVideo, sizeBytes)
        }

    suspend fun getVideoDurationMs(context: Context, uri: Uri): Long =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            } catch (_: Exception) {
                0L
            } finally {
                runCatching { retriever.release() }
            }
        }

    suspend fun loadVideoThumbnail(context: Context, uri: Uri): Bitmap? =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val frame = retriever.getFrameAtTime(
                    500_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: retriever.frameAtTime
                frame?.let { raw ->
                    val scaled = scaleDown(raw, MAX_VIDEO_FRAME_DIMENSION)
                    if (scaled != raw && !raw.isRecycled) raw.recycle()
                    scaled
                }
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

    suspend fun preparePayload(context: Context, uri: Uri): PreparedMediaPayload =
        withContext(Dispatchers.IO) {
            val (displayName, isVideo, sizeBytes) = inspectMediaMeta(context, uri)
            val mimeType = context.contentResolver.getType(uri)
                ?: if (isVideo) "video/mp4" else "image/jpeg"

            if (isVideo) {
                val retriever = MediaMetadataRetriever()
                val frames = mutableListOf<Bitmap>()
                var durationMs = 0L
                var videoW = 0
                var videoH = 0
                var totalEncoded = 0L
                try {
                    retriever.setDataSource(context, uri)
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                    videoW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull() ?: 0
                    videoH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull() ?: 0

                    val samplePointsUs = if (durationMs > 2_000L) {
                        listOf(
                            (durationMs * 80L),       // ~8% opening hook
                            (durationMs * 480L),      // ~48% mid story / demo
                            (durationMs * 860L)       // ~86% ending / CTA
                        )
                    } else {
                        listOf(0L)
                    }

                    samplePointsUs.take(MAX_VIDEO_FRAMES).forEach { timeUs ->
                        if (totalEncoded >= MAX_TOTAL_INLINE_BYTES) return@forEach
                        retriever.getFrameAtTime(
                            timeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                        )?.let { raw ->
                            val (scaled, encodedLen) = scaleAndEstimate(raw, MAX_VIDEO_FRAME_DIMENSION, 72)
                            if (totalEncoded + encodedLen <= MAX_TOTAL_INLINE_BYTES || frames.isEmpty()) {
                                frames.add(scaled)
                                totalEncoded += encodedLen
                            } else if (!scaled.isRecycled) {
                                scaled.recycle()
                            }
                            if (raw != scaled && !raw.isRecycled) raw.recycle()
                        }
                    }

                    if (frames.isEmpty()) {
                        retriever.frameAtTime?.let { raw ->
                            val (scaled, encodedLen) = scaleAndEstimate(raw, MAX_VIDEO_FRAME_DIMENSION, 72)
                            frames.add(scaled)
                            totalEncoded += encodedLen
                            if (raw != scaled && !raw.isRecycled) raw.recycle()
                        }
                    }
                } finally {
                    runCatching { retriever.release() }
                }

                PreparedMediaPayload(
                    displayName = displayName,
                    isVideo = true,
                    durationMs = durationMs,
                    sizeBytes = sizeBytes,
                    frames = frames,
                    mimeType = mimeType,
                    widthPx = videoW,
                    heightPx = videoH,
                    encodedPayloadBytes = totalEncoded
                )
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }

                val sampleSize = calculateInSampleSize(
                    bounds.outWidth.coerceAtLeast(1),
                    bounds.outHeight.coerceAtLeast(1),
                    MAX_IMAGE_DIMENSION
                )

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: error("Could not read selected image.")

                val oriented = applyExifRotation(context, uri, decoded)
                if (decoded != oriented && !decoded.isRecycled) decoded.recycle()

                val (finalBitmap, encodedBytes) = scaleAndEstimate(oriented, MAX_IMAGE_DIMENSION, 78)
                if (oriented != finalBitmap && !oriented.isRecycled) oriented.recycle()

                PreparedMediaPayload(
                    displayName = displayName,
                    isVideo = false,
                    durationMs = 0L,
                    sizeBytes = sizeBytes,
                    frames = listOf(finalBitmap),
                    mimeType = mimeType,
                    widthPx = finalBitmap.width,
                    heightPx = finalBitmap.height,
                    encodedPayloadBytes = encodedBytes
                )
            }
        }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%d:%02d".format(minutes, seconds)
    }

    fun formatSize(sizeBytes: Long): String {
        if (sizeBytes <= 0L) return ""
        val mb = sizeBytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) "%.1f MB".format(mb) else "${sizeBytes / 1024} KB"
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        if (width > maxDim || height > maxDim) {
            val halfW = width / 2
            val halfH = height / 2
            while ((halfW / inSampleSize) >= maxDim || (halfH / inSampleSize) >= maxDim) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleDown(src: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDim) return src
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val targetW = (src.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, targetW, targetH, true)
    }

    @SuppressLint("ExifInterface")
    private fun applyExifRotation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleAndEstimate(src: Bitmap, maxDim: Int, quality: Int): Pair<Bitmap, Long> {
        val scaled = scaleDown(src, maxDim)
        val out = ByteArrayOutputStream(32 * 1024)
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return scaled to out.size().toLong()
    }
}
