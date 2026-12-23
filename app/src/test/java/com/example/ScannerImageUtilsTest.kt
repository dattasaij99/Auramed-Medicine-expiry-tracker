package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.ui.scanner.ScannerImageUtils
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScannerImageUtilsTest {

    @Test
    fun `decodeCompressedBitmap accepts valid JPEG file URI`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val source = File(context.cacheDir, "test_front_capture.jpg")
            val original = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.WHITE)
            }
            FileOutputStream(source).use { out ->
                original.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            original.recycle()

            val decoded = ScannerImageUtils.decodeCompressedBitmap(context, Uri.fromFile(source))
            assertEquals(640, decoded.width)
            assertEquals(480, decoded.height)
            decoded.recycle()
            source.delete()
        }
    }

    @Test
    fun `decodeCompressedBitmap downsamples oversized images to 1600px max`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val source = File(context.cacheDir, "test_large_capture.jpg")
            val original = Bitmap.createBitmap(2400, 1800, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.LTGRAY)
            }
            FileOutputStream(source).use { out ->
                original.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            original.recycle()

            val decoded = ScannerImageUtils.decodeCompressedBitmap(context, Uri.fromFile(source))
            assertTrue("Expected width <= 1600 but was ${decoded.width}", decoded.width <= 1600)
            assertTrue("Expected height <= 1600 but was ${decoded.height}", decoded.height <= 1600)
            decoded.recycle()
            source.delete()
        }
    }

    @Test(expected = IllegalStateException::class)
    fun `decodeCompressedBitmap rejects empty image file`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val emptyFile = File(context.cacheDir, "test_empty_capture.jpg").apply {
                writeBytes(ByteArray(0))
            }
            try {
                ScannerImageUtils.decodeCompressedBitmap(context, Uri.fromFile(emptyFile))
            } finally {
                emptyFile.delete()
            }
        }
    }
}
