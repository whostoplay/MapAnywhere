// In /home/azea/Documents/Projects/Map Anywhere/composeApp/src/commonMain/kotlin/org/menagerie/tilemap/view/toolbarViews/MapPropertiesView.kt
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


@Composable
fun MapPropertiesView(
    tileMap: TileMap,
    defaultNewTileSetWidth: Int,
    defaultNewTileSetHeight: Int,
    onPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentMapLogicalWidth = tileMap.baseGridLogicalWidth ?: 0
    val currentMapLogicalHeight = tileMap.baseGridLogicalHeight ?: 0

    var mapTilesWidthInput by remember(currentMapLogicalWidth) { mutableStateOf(currentMapLogicalWidth.toString()) }
    var mapTilesHeightInput by remember(currentMapLogicalHeight) { mutableStateOf(currentMapLogicalHeight.toString()) }
    var mapDimValidationError by remember { mutableStateOf<String?>(null) }

    var defaultTileWidthInput by remember(defaultNewTileSetWidth) { mutableStateOf(defaultNewTileSetWidth.toString()) }
    var defaultTileHeightInput by remember(defaultNewTileSetHeight) { mutableStateOf(defaultNewTileSetHeight.toString()) }
    var defaultTileDimValidationError by remember { mutableStateOf<String?>(null) }

    val mapWidthFR = remember { FocusRequester() }
    val mapHeightFR = remember { FocusRequester() }
    val resizeMapFR = remember { FocusRequester() }
    val defaultTileWidthFR = remember { FocusRequester() }
    val defaultTileHeightFR = remember { FocusRequester() }
    val setDefaultDimensionsFR = remember { FocusRequester() }

    LaunchedEffect(currentMapLogicalWidth, currentMapLogicalHeight) {
        mapTilesWidthInput = currentMapLogicalWidth.toString()
        mapTilesHeightInput = currentMapLogicalHeight.toString()
        mapDimValidationError = null
    }

    LaunchedEffect(defaultNewTileSetWidth, defaultNewTileSetHeight) {
        defaultTileWidthInput = defaultNewTileSetWidth.toString()
        defaultTileHeightInput = defaultNewTileSetHeight.toString()
        defaultTileDimValidationError = null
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
            "Base Logical Dimensions (New Layer Size in Number of Tiles):",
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
                    // previous = ? // Consider if there's an element before mapWidthFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, null /* or previous element */, mapHeightFR)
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
                .padding(top = 8.dp, bottom = 16.dp) // Added bottom padding
                .fillMaxWidth()
                .focusRequester(resizeMapFR)
                .focusProperties {
                    next = defaultTileWidthFR // Points to the next section
                    previous = mapHeightFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, mapHeightFR, defaultTileWidthFR)
                }
        ) {
            Text("Set Base Logical Dimensions")
        }

        // --- MODIFICATION START: Default New Tileset Dimensions ---
        Text(
            "Default New Tileset Dimensions (Pixels):",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp, top = 8.dp) // Added top padding
        )
        OutlinedTextField(
            value = defaultTileWidthInput,
            onValueChange = {
                defaultTileWidthInput = it.filter { char -> char.isDigit() }
                defaultTileDimValidationError = null
            },
            label = { Text("Default Tile Width (px)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = defaultTileDimValidationError != null && "width" in defaultTileDimValidationError!!.lowercase(),
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .focusRequester(defaultTileWidthFR)
                .focusProperties {
                    next = defaultTileHeightFR
                    previous = resizeMapFR // Previous is the "Set Base Logical Dimensions" button
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, resizeMapFR, defaultTileHeightFR)
                }
        )
        OutlinedTextField(
            value = defaultTileHeightInput,
            onValueChange = {
                defaultTileHeightInput = it.filter { char -> char.isDigit() }
                defaultTileDimValidationError = null
            },
            label = { Text("Default Tile Height (px)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            isError = defaultTileDimValidationError != null && "height" in defaultTileDimValidationError!!.lowercase(),
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .focusRequester(defaultTileHeightFR)
                .focusProperties {
                    next = setDefaultDimensionsFR
                    previous = defaultTileWidthFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, defaultTileWidthFR, setDefaultDimensionsFR)
                }
        )
        defaultTileDimValidationError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth()
            )
        }
        Button(
            onClick = {
                val newDefaultWidth = defaultTileWidthInput.toIntOrNull()
                val newDefaultHeight = defaultTileHeightInput.toIntOrNull()
                if (newDefaultWidth != null && newDefaultWidth > 0 && newDefaultHeight != null && newDefaultHeight > 0) {
                    defaultTileDimValidationError = null
                    onPropertyChanged(
                        PropertyUpdateAction.UpdateDefaultNewTileSetDimensions(
                            newDefaultWidth,
                            newDefaultHeight
                        )
                    )
                } else {
                    var errorMsg = ""
                    if (newDefaultWidth == null || newDefaultWidth <= 0) errorMsg += "Invalid default width. "
                    if (newDefaultHeight == null || newDefaultHeight <= 0) errorMsg += "Invalid default height."
                    defaultTileDimValidationError = errorMsg.trim()
                }
            },
            modifier = Modifier
                .padding(top = 8.dp, bottom = 8.dp)
                .fillMaxWidth()
                .focusRequester(setDefaultDimensionsFR)
                .focusProperties {
                    // next = ? // What comes after this? If nothing interactive, can be null.
                    // For now, assume it's the end of interactive elements in this form.
                    // If there's an element after the informational text that is focusable, link it here.
                    previous = defaultTileHeightFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    // For now, the 'next' is null, meaning Tab will go to the next focusable element on the screen
                    // or cycle. 'Shift+Tab' goes to defaultTileHeightFR.
                    handleTabNavigation(keyEvent, defaultTileHeightFR, null /* or next element */)
                }
        ) {
            Text("Set Default New Tileset Dimensions")
        }
        // --- MODIFICATION END ---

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
        // --- MODIFICATION START: Display current default new tileset dimensions ---
        Text(
            "Default New Tileset Size: ${defaultNewTileSetWidth}px x ${defaultNewTileSetHeight}px",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        // --- MODIFICATION END ---
    }
}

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
