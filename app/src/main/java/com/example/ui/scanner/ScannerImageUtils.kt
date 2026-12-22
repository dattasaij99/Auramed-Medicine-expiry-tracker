package com.example.ui.scanner

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ScannerImageUtils {
    private const val MAX_DIMENSION_PX = 1600
    private const val SCANNER_DIR = "scanner"
    private const val MAX_CACHE_AGE_MILLIS = 24L * 60L * 60L * 1000L

    private fun cleanupStaleFiles(dir: File) {
        val cutoff = System.currentTimeMillis() - MAX_CACHE_AGE_MILLIS
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                runCatching { file.delete() }
            }
        }
    }

    fun createCaptureUri(context: Context, side: String): Uri {
        val dir = File(context.cacheDir, SCANNER_DIR).apply { mkdirs() }
        cleanupStaleFiles(dir)
        val file = File(dir, "auramed_${side}_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    /**
     * Loads an image from a camera FileProvider or Photo Picker Uri on Dispatchers.IO,
     * corrects EXIF rotation, and compresses/downsamples it below ~1600px max dimension
     * so tiny expiry/batch text stays sharp while staying well under Gemini's 20MB limit.
     */
    suspend fun decodeCompressedBitmap(context: Context, uri: Uri): Bitmap =
        withContext(Dispatchers.IO) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: throw IllegalStateException("Could not open selected image.")

            val maxSide = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxSide / (sampleSize * 2) >= MAX_DIMENSION_PX) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: throw IllegalStateException("Could not decode image.")

            val rotationDegrees = readExifRotation(context, uri)
            val rotated = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                val out = Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                if (out !== rawBitmap) rawBitmap.recycle()
                out
            } else {
                rawBitmap
            }

            val currentMax = max(rotated.width, rotated.height)
            val scaled = if (currentMax > MAX_DIMENSION_PX) {
                val ratio = MAX_DIMENSION_PX.toFloat() / currentMax.toFloat()
                val targetW = (rotated.width * ratio).roundToInt().coerceAtLeast(1)
                val targetH = (rotated.height * ratio).roundToInt().coerceAtLeast(1)
                val out = rotated.scale(targetW, targetH, filter = true)
                if (out !== rotated) rotated.recycle()
                out
            } else {
                rotated
            }

            // Persist a compressed JPEG copy in app cache for reliable retries & preview reuse
            val dir = File(context.cacheDir, SCANNER_DIR).apply { mkdirs() }
            cleanupStaleFiles(dir)
            val compressedFile = File(dir, "processed_${System.currentTimeMillis()}.jpg")
            FileOutputStream(compressedFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }

            scaled
        }

    // minSdk 24 natively supports android.media.ExifInterface(InputStream) without an extra AndroidX artifact.
    @SuppressLint("ExifInterface")
    private fun readExifRotation(context: Context, uri: Uri): Float = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
    }.getOrDefault(0f)
}
