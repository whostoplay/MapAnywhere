package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row // Added
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.Icons // Added
import androidx.compose.material.icons.filled.KeyboardArrowDown // Added
import androidx.compose.material.icons.filled.KeyboardArrowUp // Added
import androidx.compose.material3.Icon // Added
import androidx.compose.material3.IconButton // Added
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.Platform
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.getCurrentPlatform
import org.menagerie.tilemap.util.ImageDropArea

@Composable
fun PaletteOrDropArea(
    modifier: Modifier = Modifier,
    allTileSetsInMap: Map<Int, TileSet>?,
    currentActiveTileSet: TileSet?,
    selectedTileIdInPalette: Int?, // TGID
    initialNewTileSetAssumedWidth: Int,
    initialNewTileSetAssumedHeight: Int,
    paletteError: String?,
    transientPaletteSuccessMessage: String?,
    onImageReceived: (imageBitmap: ImageBitmap, fileName: String) -> Unit,
    onDropAreaError: (message: String) -> Unit,
    onPaletteTileSelected: (globalTileId: Int) -> Unit,
    onPaletteTabSelected: (tileSet: TileSet) -> Unit,
    onAddNewTileSetRequested: () -> Unit,
    showImageDropAreaAsContent: Boolean,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
) {
    val displayAssumedWidth = initialNewTileSetAssumedWidth
    val displayAssumedHeight = initialNewTileSetAssumedHeight

    // --- MODIFICATION START ---
    Column(modifier = modifier.fillMaxWidth()) { // Changed from fillMaxSize to fillMaxWidth
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) // Optional: background for header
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
            // Original content of the Column, now conditional
            val orderedTileSets = remember(allTileSetsInMap) {
                allTileSetsInMap?.values?.sortedBy { it.id } ?: emptyList()
            }

            val selectedPaletteTabIndex = remember(currentActiveTileSet, orderedTileSets, showImageDropAreaAsContent) {
                if (showImageDropAreaAsContent && orderedTileSets.isNotEmpty()) {
                    orderedTileSets.size
                } else {
                    currentActiveTileSet?.let { activeTs ->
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
                                selected = index == selectedPaletteTabIndex && !showImageDropAreaAsContent,
                                onClick = { onPaletteTabSelected(ts) },
                                text = { Text(ts.name, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        if (orderedTileSets.isNotEmpty()) {
                            Tab(
                                selected = showImageDropAreaAsContent,
                                onClick = { onAddNewTileSetRequested() },
                                modifier = Modifier.widthIn(min = 48.dp, max = 64.dp),
                                text = { Text("+", style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            if (showImageDropAreaAsContent || (orderedTileSets.isEmpty() && currentActiveTileSet == null)) {
                ImageDropArea(
                    modifier = Modifier
                        .weight(1f) // This weight will now apply to the remaining space if expanded
                        .fillMaxWidth()
                        .padding(8.dp),
                    onImageReceived = onImageReceived,
                    onError = onDropAreaError,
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

                                transientPaletteSuccessMessage?.let { successMsg ->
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
            } else if (currentActiveTileSet != null) {
                TilePalette(
                    currentTileSet = currentActiveTileSet,
                    currentBrushId = selectedTileIdInPalette,
                    onTileSelected = onPaletteTileSelected,
                    modifier = Modifier.weight(1f).padding(8.dp) // This weight will now apply to the remaining space if expanded
                )
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f) // This weight will now apply to the remaining space if expanded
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
        } else {
            // Content for collapsed state (currently nothing, header is always visible)
            // The Column will size to its header.
        }
    }
    // --- MODIFICATION END ---
}
