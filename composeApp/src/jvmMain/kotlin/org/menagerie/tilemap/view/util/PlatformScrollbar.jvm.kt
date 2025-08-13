package org.menagerie.tilemap.view.util

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxScope

@OptIn(ExperimentalFoundationApi::class)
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
    // This actual implementation assumes it's placed directly inside a BoxScope
    // and will use modifier parameter on individual scrollbars if complex layout is needed,
    // or align them directly.

    if (isHorizontalScrollNeeded) {
        HorizontalScrollbar(
            modifier = Modifier // This Modifier instance is for THIS scrollbar
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(end = if (isVerticalScrollNeeded) 12.dp else 0.dp)
                .then(modifier), // Allow passing additional modifiers
            adapter = rememberScrollbarAdapter(horizontalScrollState),
            style = LocalScrollbarStyle.current.copy(
                thickness = 10.dp,
                hoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                unhoverColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            )
        )
    }

    if (isVerticalScrollNeeded) {
        VerticalScrollbar(
            modifier = Modifier // This Modifier instance is for THIS scrollbar
                .align(Alignment.CenterEnd) // BoxScope.align
                .fillMaxHeight()
                .padding(bottom = if (isHorizontalScrollNeeded) 12.dp else 0.dp)
                .then(modifier), // Allow passing additional modifiers
            adapter = rememberScrollbarAdapter(verticalScrollState),
            style = LocalScrollbarStyle.current.copy(
                thickness = 10.dp,
                hoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                unhoverColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            )
        )
    }
}