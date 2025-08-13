package org.menagerie.tilemap.view.util

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun BoxScope.PlatformSpecificScrollbars(
    modifier: Modifier,
    horizontalScrollState: ScrollState,
    verticalScrollState: ScrollState,
    isHorizontalScrollNeeded: Boolean,
    isVerticalScrollNeeded: Boolean,
    viewportWidth: Float,
    viewportHeight: Float,
    contentWidth: Float,
    contentHeight: Float
) {
    //TODO : Figure out Scroll on Web
}