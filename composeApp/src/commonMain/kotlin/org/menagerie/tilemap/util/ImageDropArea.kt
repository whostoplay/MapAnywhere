package org.menagerie.tilemap.util

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap

@Composable
expect fun ImageDropArea(
    modifier: Modifier = Modifier,
    onImageReceived: (imageBitmap: ImageBitmap, imageData: ByteArray, fileName: String) -> Unit,
    onError:(message:String) -> Unit,
    content: @Composable BoxScope.() -> Unit
)