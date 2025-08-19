package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.Platform
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.getCurrentPlatform
import org.menagerie.tilemap.util.ImageDropArea

data class PaletteActions(
    val onImageReceived: (imageBitmap: ImageBitmap, fileName: String) -> Unit,
    val onDropAreaError: (message: String) -> Unit,
    val onPaletteTileSelected: (globalTileId: Int) -> Unit,
    val onPaletteTabSelected: (tileSet: TileSet) -> Unit,
    val onAddNewTileSetRequested: () -> Unit
)

data class PaletteState(
    val allTileSetsInMap: Map<Int, TileSet>?,
    val currentActiveTileSet: TileSet?,
    val selectedTileIdInPalette: Int?,
    val initialNewTileSetAssumedWidth: Int,
    val initialNewTileSetAssumedHeight: Int,
    val paletteError: String?,
    val transientPaletteSuccessMessage: String?,
    val showImageDropAreaAsContent: Boolean
)

@Composable
fun PaletteOrDropArea(
    modifier: Modifier = Modifier,
    paletteState: PaletteState,
    paletteError: String?,
    actions: PaletteActions,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onResize: (Dp) -> Unit,
    currentHeight: Dp,
) {
    val currentOnResize by rememberUpdatedState(onResize)
    val displayAssumedWidth = paletteState.initialNewTileSetAssumedWidth
    val displayAssumedHeight = paletteState.initialNewTileSetAssumedHeight

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp) // Height of the draggable area
                .background(Color.Transparent) // Can be styled later
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val heightDelta = -dragAmount.y.toDp()
                        currentOnResize(heightDelta)
                    }
                }
        ) {

        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 4.dp, vertical = 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onToggleExpanded) {
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                    contentDescription = if (isExpanded) "Collapse Palette" else "Expand Palette"
                )
            }
        }

        if (isExpanded) {
            val orderedTileSets = remember(paletteState.allTileSetsInMap) {
                paletteState.allTileSetsInMap?.values?.sortedBy { it.id } ?: emptyList()
            }

            val selectedPaletteTabIndex = remember(paletteState.currentActiveTileSet, orderedTileSets, paletteState.showImageDropAreaAsContent) {
                if (paletteState.showImageDropAreaAsContent && orderedTileSets.isNotEmpty()) {
                    orderedTileSets.size
                } else {
                    paletteState.currentActiveTileSet?.let { activeTs ->
                        orderedTileSets.indexOfFirst { it.id == activeTs.id }
                    } ?: -1
                }
            }

            val shouldShowAnyTabs = orderedTileSets.isNotEmpty()

            if (shouldShowAnyTabs) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(),
                    contentAlignment = Alignment.TopStart
                ) {
                    ScrollableTabRow(
                        selectedTabIndex = selectedPaletteTabIndex.coerceIn(
                            0,
                            if (orderedTileSets.isNotEmpty()) orderedTileSets.size else 0
                        ),
                        edgePadding = 0.dp
                    ) {
                        orderedTileSets.forEachIndexed { index, ts ->
                            Tab(
                                selected = index == selectedPaletteTabIndex && !paletteState.showImageDropAreaAsContent,
                                onClick = { actions.onPaletteTabSelected(ts) },
                                text = { Text(ts.name, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        if (orderedTileSets.isNotEmpty()) {
                            Tab(
                                selected = paletteState.showImageDropAreaAsContent,
                                onClick = { actions.onAddNewTileSetRequested() },
                                modifier = Modifier.widthIn(min = 48.dp, max = 64.dp),
                                text = { Text("+", style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))


            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (paletteState.showImageDropAreaAsContent || (orderedTileSets.isEmpty() && paletteState.currentActiveTileSet == null)) {
                    ImageDropArea(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(8.dp),
                        onImageReceived = actions.onImageReceived,
                        onError = actions.onDropAreaError,
                        content = {
                            Box(
                                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(8.dp)
                                ) {
                                    var messageDisplayed = false

                                    paletteState.transientPaletteSuccessMessage?.let { successMsg ->
                                        Text(
                                            text = successMsg,
                                            color = MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.padding(bottom = 8.dp),
                                            textAlign = TextAlign.Center
                                        )
                                        messageDisplayed = true
                                    }

                                    paletteError?.let { errorMsg ->
                                        Text(
                                            text = errorMsg,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.padding(bottom = 8.dp),
                                            textAlign = TextAlign.Center
                                        )
                                        messageDisplayed = true
                                    }

                                    val instructionColor = if (paletteError != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }

                                    if (!messageDisplayed) {
                                        Text(
                                            "Load New Tileset",
                                            color = instructionColor,
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.padding(bottom = 4.dp)
                                        )
                                    }

                                    Text(
                                        when (getCurrentPlatform()) {
                                            Platform.Desktop -> if (!messageDisplayed) "Drop PNG file or Click" else "Using assumed size below:"
                                            Platform.Android -> if (!messageDisplayed) "Tap to Select PNG Image" else "Using assumed size below:"
                                            Platform.Web -> if (!messageDisplayed) "Click to Select PNG Image" else "Using assumed size below:"
                                            Platform.Unknown -> if (!messageDisplayed) "Load Tileset (PNG)" else "Using assumed size below:"
                                        },
                                        color = instructionColor,
                                        style = if (!messageDisplayed) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                    Text(
                                        "Assumed Tile Size: ${displayAssumedWidth}x${displayAssumedHeight}px",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = instructionColor,
                                        modifier = Modifier.padding(top = 4.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    )
                } else if (paletteState.currentActiveTileSet != null) {
                    TilePalette(
                        currentTileSet = paletteState.currentActiveTileSet,
                        currentBrushId = paletteState.selectedTileIdInPalette,
                        onTileSelected = actions.onPaletteTileSelected,
                        modifier = Modifier.weight(1f).padding(8.dp) // Takes remaining space in this inner Column
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f) // Takes remaining space in this inner Column
                            .fillMaxWidth()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Select a tileset tab to view its tiles.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
