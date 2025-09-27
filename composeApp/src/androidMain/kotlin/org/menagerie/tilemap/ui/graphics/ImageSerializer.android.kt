package org.menagerie.tilemap.ui.graphics

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream

actual fun imageBitmapToEncodedByteArray(imageBitmap: ImageBitmap?): ByteArray? {
    if (imageBitmap == null) return null
    return try {
        val androidBitmap: Bitmap = imageBitmap.asAndroidBitmap()
        ByteArrayOutputStream().use { outputStream ->
            val success = androidBitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            if (success) {
                outputStream.toByteArray()
            } else {
                null // Compression failed
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

actual fun encodedByteArrayToImageBitmap(byteArray: ByteArray?): ImageBitmap? {
    if (byteArray == null || byteArray.isEmpty()) return null
    return try {
        val androidBitmap = BitmapFactory.decodeByteArray(byteArray, 0, byteArray.size)
        androidBitmap?.asImageBitmap()
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}