package org.menagerie.tilemap.util

import android.database.Cursor
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
actual fun ImageDropArea(
    modifier: Modifier,
    onImageReceived: (ImageBitmap, ByteArray, String) -> Unit,
    onError: (String) -> Unit,
    content: @Composable (BoxScope.() -> Unit)
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) {
            return@rememberLauncherForActivityResult
        }

        scope.launch {
            try {

                var fileName = "unknown_tileset" // Default name
                // context.contentResolver is a standard Android API
                val cursor: Cursor? = context.contentResolver.query(uri, null, null, null, null)

                cursor?.use { // .use ensures the cursor is closed automatically
                    if (it.moveToFirst()) {
                        // OpenableColumns.DISPLAY_NAME is a standard Android SDK constant
                        val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIndex != -1) { // Check if the column exists
                            val displayName = it.getString(nameIndex)
                            if (displayName != null) { // getString can return null
                                fileName = displayName
                            }
                        }
                    }
                }
                // Standard Kotlin string manipulation
                val fileNameWithoutExtension = fileName.substringBeforeLast('.', fileName)


                val imageData: ByteArray = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    ByteArrayOutputStream().use { byteArrayOutputStream ->
                        inputStream.copyTo(byteArrayOutputStream)
                        byteArrayOutputStream.toByteArray()
                    }
                } ?: run {
                    withContext(Dispatchers.Main) {
                        onError("Failed to open image stream or stream was null.")
                    }
                    return@launch
                }


                if (imageData.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        onError("Selected image is empty.")
                    }
                    return@launch
                }

                val androidBitmap = BitmapFactory.decodeByteArray(imageData, 0, imageData.size)

                if (androidBitmap != null) {
                    val imageBitmap = androidBitmap.asImageBitmap()
                    withContext(Dispatchers.Main) {
                        onImageReceived(imageBitmap, imageData, fileNameWithoutExtension)
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        onError("Failed to decode image.")
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError("Error processing image: ${e.message}")
                }
            }
        }
    }

    Box(
        modifier = modifier.clickable {
            imagePickerLauncher.launch("image/png")
        }
    ) {
        content()
    }
}