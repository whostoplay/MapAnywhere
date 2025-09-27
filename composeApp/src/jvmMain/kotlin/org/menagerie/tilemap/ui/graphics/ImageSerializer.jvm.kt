package org.menagerie.tilemap.ui.graphics

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import androidx.compose.ui.graphics.toComposeImageBitmap

actual fun imageBitmapToEncodedByteArray(imageBitmap: ImageBitmap?): ByteArray? {
    if (imageBitmap == null) return null
    return try {
        val bufferedImage: BufferedImage = imageBitmap.toAwtImage()
        ByteArrayOutputStream().use { outputStream ->
            ImageIO.write(bufferedImage, "PNG", outputStream)
            outputStream.toByteArray()
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

actual fun encodedByteArrayToImageBitmap(byteArray: ByteArray?): ImageBitmap? {
    if (byteArray == null || byteArray.isEmpty()) return null
    return try {
        ByteArrayInputStream(byteArray).use { inputStream ->
            val bufferedImage = ImageIO.read(inputStream)
            bufferedImage.toComposeImageBitmap()
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}