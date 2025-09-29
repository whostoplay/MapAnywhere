package org.menagerie.tilemap.ui.graphics

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image



actual fun imageBitmapToEncodedByteArray(imageBitmap: ImageBitmap?): ByteArray? {
    if (imageBitmap == null) return null
    return try {
        val skiaImage = imageBitmap.asSkiaBitmap()
        val encodedData = Image.makeFromBitmap(skiaImage).encodeToData(EncodedImageFormat.PNG)
        encodedData?.bytes // Extract the ByteArray from the encoded data
    } catch (e: Exception) {
        println("Error encoding ImageBitmap to PNG ByteArray: ${'$'}e")
        null
    }
}


actual fun encodedByteArrayToImageBitmap(byteArray: ByteArray?): ImageBitmap? {
    if (byteArray == null || byteArray.isEmpty()) return null
    return try {
        val skiaImage = Image.makeFromEncoded(byteArray)
        skiaImage.toComposeImageBitmap() // Convert Skia Image to Compose ImageBitmap
    } catch (e: Exception) {
        // Log or handle exception as appropriate for your application
        println("Error decoding ByteArray to ImageBitmap: ${'$'}e")
        null
    }
}