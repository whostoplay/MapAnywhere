// File: org/menagerie/tilemap/view/toolbarViews/MapPropertiesView.kt
package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileMap
// Removed imports related to active layer tile dimensions/shape as they move to LayerPropertiesView
// import org.menagerie.tilemap.model.TileShape
// import org.menagerie.tilemap.model.DEFAULT_TILE_PIXEL_WIDTH
// import org.menagerie.tilemap.model.DEFAULT_TILE_PIXEL_HEIGHT
// import org.menagerie.tilemap.model.MapLayer

@Composable
fun MapPropertiesView(
    tileMap: TileMap,
    onPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    modifier: Modifier = Modifier
) {
    // Determine base grid dimensions.
    // If baseGridLogicalWidth/Height are not set, it might imply they are derived
    // from canvas size and a 'default' or 'primary layer's' tile size.
    // For now, let's assume if they are null, the user needs to set them.
    // Or, you might want a default initial calculation if they are null.
    val currentMapLogicalWidth = tileMap.baseGridLogicalWidth ?: 0 // Or some default like 20
    val currentMapLogicalHeight = tileMap.baseGridLogicalHeight ?: 0 // Or some default like 15

    var mapTilesWidthInput by remember(currentMapLogicalWidth) { mutableStateOf(currentMapLogicalWidth.toString()) }
    var mapTilesHeightInput by remember(currentMapLogicalHeight) { mutableStateOf(currentMapLogicalHeight.toString()) }
    var mapDimValidationError by remember { mutableStateOf<String?>(null) }

    val mapWidthFR = remember { FocusRequester() }
    val mapHeightFR = remember { FocusRequester() }
    val resizeMapFR = remember { FocusRequester() }
    // Removed FocusRequesters related to tile pixel dimensions

    LaunchedEffect(currentMapLogicalWidth, currentMapLogicalHeight) {
        mapTilesWidthInput = currentMapLogicalWidth.toString()
        mapTilesHeightInput = currentMapLogicalHeight.toString()
        mapDimValidationError = null
    }

    LaunchedEffect(Unit) {
        try {
            mapWidthFR.requestFocus()
        } catch (e: Exception) {
            println("MapPropertiesView: Error during initial requestFocus: ${e.message}")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Map Properties",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Text(
            "Base Logical Dimensions (Number of Tiles):",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )
        OutlinedTextField(
            value = mapTilesWidthInput,
            onValueChange = {
                mapTilesWidthInput = it.filter { char -> char.isDigit() }
                mapDimValidationError = null
            },
            label = { Text("Base Width in Tiles") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = mapDimValidationError != null && "width" in mapDimValidationError!!.lowercase(),
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .focusRequester(mapWidthFR)
                .focusProperties {
                    next = mapHeightFR
                    // previous = someOtherElement // Update if there's an element before this
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, null /*or previous element*/, mapHeightFR)
                }
        )
        OutlinedTextField(
            value = mapTilesHeightInput,
            onValueChange = {
                mapTilesHeightInput = it.filter { char -> char.isDigit() }
                mapDimValidationError = null
            },
            label = { Text("Base Height in Tiles") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            isError = mapDimValidationError != null && "height" in mapDimValidationError!!.lowercase(),
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .focusRequester(mapHeightFR)
                .focusProperties {
                    next = resizeMapFR
                    previous = mapWidthFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, mapWidthFR, resizeMapFR)
                }
        )
        mapDimValidationError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth()
            )
        }
        Button(
            onClick = {
                val newWidth = mapTilesWidthInput.toIntOrNull()
                val newHeight = mapTilesHeightInput.toIntOrNull()
                if (newWidth != null && newWidth > 0 && newHeight != null && newHeight > 0) {
                    mapDimValidationError = null
                    onPropertyChanged(PropertyUpdateAction.UpdateMapSize(newWidth, newHeight))
                } else {
                    var errorMsg = ""
                    if (newWidth == null || newWidth <= 0) errorMsg += "Invalid base width. "
                    if (newHeight == null || newHeight <= 0) errorMsg += "Invalid base height."
                    mapDimValidationError = errorMsg.trim()
                }
            },
            modifier = Modifier
                .padding(top = 8.dp, bottom = 8.dp)
                .fillMaxWidth()
                .focusRequester(resizeMapFR)
                .focusProperties {
                    // next = someOtherElement // Update if there's an element after this
                    previous = mapHeightFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, mapHeightFR, null /* or next element */)
                }
        ) {
            Text("Set Base Logical Dimensions")
        }

        // Removed "Active Layer Tile Pixel Dimensions" section

        Divider(modifier = Modifier.padding(vertical = 16.dp))

        // Informational display
        Text(
            "Map Canvas: ${tileMap.canvasPixelWidth}px x ${tileMap.canvasPixelHeight}px",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Current Base Grid: ${currentMapLogicalWidth} tiles x ${currentMapLogicalHeight} tiles",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // Optionally, show number of layers or other map-wide info
        Text(
            "Number of Layers: ${tileMap.layers.size}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            "Number of Tilesets: ${tileMap.tileSets.size}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

// handleTabNavigation function remains the same
fun handleTabNavigation(
    keyEvent: KeyEvent,
    previousRequester: FocusRequester?,
    nextRequester: FocusRequester?
): Boolean {
    if (keyEvent.key == Key.Tab && keyEvent.type == KeyEventType.KeyDown) {
        if (keyEvent.isShiftPressed) {
            previousRequester?.requestFocus()
        } else {
            nextRequester?.requestFocus()
        }
        return true
    }
    return false
}
