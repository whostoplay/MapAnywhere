package org.menagerie.tilemap.util

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap

@Composable
internal expect fun ImageDropArea(
    modifier: Modifier,
    onImageReceived: (imageBitmap: ImageBitmap, name: String) -> Unit,
    onError: (message: String) -> Unit, // For errors within ImageDropArea itself
    content: @Composable BoxScope.() -> Unit
)