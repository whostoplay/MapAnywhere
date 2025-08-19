package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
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
    showImageDropAreaAsContent: Boolean
) {
    val displayAssumedWidth = initialNewTileSetAssumedWidth
    val displayAssumedHeight = initialNewTileSetAssumedHeight

    val orderedTileSets = remember(allTileSetsInMap) {
        allTileSetsInMap?.values?.sortedBy { it.id } ?: emptyList()
    }

    val selectedPaletteTabIndex = remember(currentActiveTileSet, orderedTileSets, showImageDropAreaAsContent) {
        // If showImageDropAreaAsContent is true, and we intend to show the "+" tab,
        // its index will be after all existing tileset tabs.
        if (showImageDropAreaAsContent && orderedTileSets.isNotEmpty()) { // Condition for "+" tab being selected
            orderedTileSets.size
        } else {
            currentActiveTileSet?.let { activeTs ->
                orderedTileSets.indexOfFirst { it.id == activeTs.id }
            } ?: -1 // No specific tileset tab selected, or "+" tab not forced and no tilesets.
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Condition for showing the TabRow at all:
        // Show if there are tilesets OR if the drop area is explicitly requested (which might imply the "+" tab).
        // However, the "+" tab itself will now have its own condition.
        val shouldShowAnyTabs = orderedTileSets.isNotEmpty()

        if (shouldShowAnyTabs) { // Only show TabRow if there are tilesets to display or to add to
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                contentAlignment = Alignment.TopStart
            ) {
                ScrollableTabRow(
                    selectedTabIndex = selectedPaletteTabIndex.coerceIn(
                        0,
                        // The max index depends on whether the "+" tab is present
                        if (orderedTileSets.isNotEmpty()) orderedTileSets.size else 0 // size for existing, size + 1 if "+" is shown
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
                    // --- MODIFICATION START ---
                    // Only show the "+" tab if there is at least one tileset already.
                    if (orderedTileSets.isNotEmpty()) {
                        Tab(
                            selected = showImageDropAreaAsContent, // This tab is selected if we are in "add new" mode
                            onClick = { onAddNewTileSetRequested() },
                            modifier = Modifier.widthIn(min = 48.dp, max = 64.dp),
                            text = { Text("+", style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                    // --- MODIFICATION END ---
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        // Logic for showing ImageDropArea or TilePalette
        if (showImageDropAreaAsContent || (orderedTileSets.isEmpty() && currentActiveTileSet == null) ) {
            ImageDropArea(
                modifier = Modifier
                    .weight(1f)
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
                currentBrushId = selectedTileIdInPalette, // Changed from currentBrushId
                onTileSelected = onPaletteTileSelected,
                modifier = Modifier.weight(1f).padding(8.dp)
            )
        } else { // This case implies orderedTileSets is not empty, but no specific tileset is active, and not showing drop area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                // Message when tilesets exist but none are selected and drop area isn't forced.
                Text(
                    "Select a tileset tab to view its tiles.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}