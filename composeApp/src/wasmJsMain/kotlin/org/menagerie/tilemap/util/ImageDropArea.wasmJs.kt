package org.menagerie.tilemap.util

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.browser.document
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array
import org.khronos.webgl.get
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.events.Event
import org.w3c.files.File
import org.w3c.files.FileReader

@Composable
actual fun ImageDropArea(
    modifier: Modifier,
    onImageReceived: (ImageBitmap, ByteArray, String) -> Unit,
    onError: (String) -> Unit,
    content: @Composable (BoxScope.() -> Unit)
) {
    val scope = rememberCoroutineScope()

    val fileInput = remember {
        (document.createElement("input") as HTMLInputElement).apply {
            type = "file"
            accept = "image/png"
            style.display = "none"
            addEventListener("change") { event: Event ->
                val files = (event.target as? HTMLInputElement)?.files
                val file = files?.item(0)
                if (file != null) {
                    processFile(file, scope, onImageReceived, onError)
                }
            }
            document.body?.appendChild(this)
        }
    }

    Box(
        modifier = modifier.clickable {
            fileInput.click()
        }
    ) {
        content()
    }
}

private fun processFile(
    file: File,
    scope: kotlinx.coroutines.CoroutineScope,
    onImageReceived: (imageBitmap: ImageBitmap, imageData: ByteArray, fileName: String) -> Unit,
    onError: (message: String) -> Unit
) {
    val reader = FileReader()
    reader.onload = { event ->
        scope.launch {
            try {
                val currentEventTarget = event.target
                if (currentEventTarget == null) {
                    withContext(Dispatchers.Main) { onError("File reader event target is null.") }
                    return@launch
                }

                val fileReaderResult = (currentEventTarget as FileReader).result
                if (fileReaderResult == null || fileReaderResult !is ArrayBuffer) {
                    withContext(Dispatchers.Main) { onError("File reader result is not an ArrayBuffer.") }
                    return@launch
                }

                val anArrayBuffer: ArrayBuffer = fileReaderResult


                val jsInt8ArrayTyped = Int8Array(anArrayBuffer)
                val len: Int = jsInt8ArrayTyped.length

                val kotlinByteArray = ByteArray(len) { idx: Int ->
                    val byteValue: Byte = jsInt8ArrayTyped[idx]
                    byteValue
                }

                if (kotlinByteArray.isEmpty()) {
                    withContext(Dispatchers.Main) { onError("Selected image is empty.") }
                    return@launch
                }

                val skiaImage = Image.makeFromEncoded(kotlinByteArray)
                val imageBitmap = skiaImage.toComposeImageBitmap()


                withContext(Dispatchers.Main) {
                    onImageReceived(imageBitmap, kotlinByteArray, file.name.removeSuffix(".png"))
                }

            } catch (e: Exception) {
                println("Error processing file: ${e.message} \n ${e.stackTraceToString()}")
                val errorMessage = e.message ?: "Unknown error"
                val causeMessage = e.cause?.message ?: ""
                println("Cause: $causeMessage")

                withContext(Dispatchers.Main) { onError("Error processing file: $errorMessage $causeMessage") }
            }
        }
    }
    reader.onerror = {
        scope.launch(Dispatchers.Main) {
            val errorDetails = reader.error?.toString() ?: "Unknown read error"
            onError("Error reading file: $errorDetails")
        }
    }
    reader.readAsArrayBuffer(file)
}