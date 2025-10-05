package org.menagerie.tilemap.view

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.AutotileRulePreset
import org.menagerie.tilemap.model.AutotileRules // From MapData.kt
import org.menagerie.tilemap.model.Terrain       // From MapData.kt
import org.menagerie.tilemap.model.TileSet        // From MapData.kt

// Enum for Autotile Rule Presets


@Composable
fun TerrainEditorPanel(
    terrain: Terrain?,
    baseTileSet: TileSet?,
    modifier: Modifier = Modifier,
    onToggleTileActive: (localTileId: Int) -> Unit,
    onApplyPresetToTerrain: (preset: AutotileRulePreset) -> Unit,
    onRequestChangeBaseTileSet: () -> Unit,
) {
    if (terrain == null || baseTileSet == null) {
        Box(modifier = modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text(
                "No Terrain selected or base TileSet missing.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    var focusedLocalTileId by remember { mutableStateOf<Int?>(null) }
    var presetDropdownExpanded by remember { mutableStateOf(false) }

    val density = LocalDensity.current
    val gridStrokeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
    val inactiveOverlayColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    val outerHighlightBorderColor = Color.Black
    val innerHighlightBorderColor = Color.White
    val highlightStrokeWidthPx = remember(density) { with(density) { 3.dp.toPx() } }
    val gridCellStrokeWidthPx = remember(density) { with(density) { 1.dp.toPx() } }

    Column(modifier = modifier.fillMaxSize()) {
        Text(
            "Editing Terrain: ${terrain.name} (using TileSet: ${baseTileSet.name}) - Strategy: ${terrain.autoTileStrategy.name.replace('_', ' ')
                .lowercase()
                .apply { replaceFirstChar { it.uppercaseChar() } } //because capitalize is depreciated lol
            }",
            modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .weight(1f),
            verticalAlignment = Alignment.Top
        ) {
            // Column for controls on the left
            Column(
                modifier = Modifier
                    .padding(start = 8.dp, end = 4.dp)
                    .fillMaxHeight(), // Allow column to take height
                horizontalAlignment = Alignment.Start
            ) {
                // Preset Selector
                Box {
                    TextButton(onClick = { presetDropdownExpanded = true }) {
                        Text(
                            text = terrain.autoTileStrategy.name
                                .replace('_', ' ')
                                .lowercase()
                                .split(' ')
                                .joinToString(" ") { word ->
                                    word.replaceFirstChar { it.uppercaseChar() }
                                }
                        )
                        Icon(
                            Icons.Default.ArrowDropDown,
                            contentDescription = "Select Autotile Strategy"
                        )
                    }
                    DropdownMenu(
                        expanded = presetDropdownExpanded,
                        onDismissRequest = { presetDropdownExpanded = false }
                    ) {
                        AutotileRulePreset.entries.forEach { preset ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = preset.name
                                            .replace('_', ' ')
                                            .lowercase()
                                            .split(' ')
                                            .joinToString(" ") { word ->
                                                word.replaceFirstChar { it.uppercaseChar() }
                                            }
                                    )
                                },
                                onClick = {
                                    onApplyPresetToTerrain(preset)
                                    presetDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp)) // Space between controls

                // Button to change the base TileSet for the Terrain
                Button(
                    onClick = { onRequestChangeBaseTileSet() },
                    // modifier = Modifier.padding(start = 4.dp) // Padding handled by Column/Spacer
                ) {
                    Text("Change Tileset")
                }
            }

            // Spacer to push canvas to the right, or use weight on canvas Box if controls should have fixed width
            // Spacer(Modifier.width(8.dp))

            // Box containing the Canvas for the tile grid
            Box(
                modifier = Modifier
                    .weight(1f) // Canvas takes remaining width
                    .padding(horizontal = 4.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                if (baseTileSet.sourceImage != null) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(
                                baseTileSet.sourceImage.width.toFloat() / baseTileSet.sourceImage.height.toFloat()
                            )
                            .fillMaxSize() // Fill the weighted Box
                            .clipToBounds()
                            .background(Color.DarkGray)
                    ) {
                        Image(
                            bitmap = baseTileSet.sourceImage,
                            contentDescription = "Tileset: ${baseTileSet.name}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(baseTileSet, terrain.terrainTiles, terrain.autoTileStrategy) { // Include dependencies
                                    detectTapGestures { offset ->
                                        val canvasWidth = size.width.toFloat()
                                        val canvasHeight = size.height.toFloat()
                                        if (baseTileSet.columns > 0 && baseTileSet.rows > 0) {
                                            val tileDisplayWidthForTap = canvasWidth / baseTileSet.columns
                                            val tileDisplayHeightForTap = canvasHeight / baseTileSet.rows
                                            if (tileDisplayWidthForTap > 0 && tileDisplayHeightForTap > 0) {
                                                val col = (offset.x / tileDisplayWidthForTap).toInt()
                                                val row = (offset.y / tileDisplayHeightForTap).toInt()
                                                if (col >= 0 && col < baseTileSet.columns &&
                                                    row >= 0 && row < baseTileSet.rows
                                                ) {
                                                    val localTileId = row * baseTileSet.columns + col
                                                    focusedLocalTileId = localTileId
                                                    onToggleTileActive(localTileId)
                                                }
                                            }
                                        }
                                    }
                                }
                        ) {
                            val canvasWidth = size.width
                            val canvasHeight = size.height
                            if (baseTileSet.columns > 0 && baseTileSet.rows > 0) {
                                val tileDisplayWidth = canvasWidth / baseTileSet.columns
                                val tileDisplayHeight = canvasHeight / baseTileSet.rows
                                for (rowNum in 0 until baseTileSet.rows) {
                                    for (colNum in 0 until baseTileSet.columns) {
                                        val currentTileX = colNum * tileDisplayWidth
                                        val currentTileY = rowNum * tileDisplayHeight
                                        val currentLocalTileId = rowNum * baseTileSet.columns + colNum
                                        drawRect(
                                            color = gridStrokeColor,
                                            topLeft = Offset(currentTileX, currentTileY),
                                            size = Size(tileDisplayWidth, tileDisplayHeight),
                                            style = Stroke(gridCellStrokeWidthPx)
                                        )
                                        val terrainTile = terrain.terrainTiles[currentLocalTileId]
                                        val isActive = terrainTile?.isActive ?: false
                                        if (!isActive) {
                                            drawRect(
                                                color = inactiveOverlayColor,
                                                topLeft = Offset(currentTileX, currentTileY),
                                                size = Size(tileDisplayWidth, tileDisplayHeight)
                                            )
                                        }
                                        if (focusedLocalTileId == currentLocalTileId) {
                                            drawRect(
                                                color = outerHighlightBorderColor,
                                                topLeft = Offset(currentTileX, currentTileY),
                                                size = Size(tileDisplayWidth, tileDisplayHeight),
                                                style = Stroke(highlightStrokeWidthPx)
                                            )
                                            val insetPx = highlightStrokeWidthPx / 2f
                                            drawRect(
                                                color = innerHighlightBorderColor,
                                                topLeft = Offset(currentTileX + insetPx, currentTileY + insetPx),
                                                size = Size(tileDisplayWidth - highlightStrokeWidthPx, tileDisplayHeight - highlightStrokeWidthPx),
                                                style = Stroke(highlightStrokeWidthPx / 2f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text("Tileset '${baseTileSet.name}' has no source image loaded.")
                }
            }
        }
    }
}
