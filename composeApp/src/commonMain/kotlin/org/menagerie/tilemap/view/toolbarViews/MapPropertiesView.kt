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
    tileMap: TileMap, // Keep tileMap for other properties like canvas size, layer/tileset count
    currentDefaultNewLayerGridWidth: Int, // New parameter
    currentDefaultNewLayerGridHeight: Int, // New parameter
    defaultNewTileSetWidth: Int,
    defaultNewTileSetHeight: Int,
    onPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    modifier: Modifier = Modifier
) {
    // Renamed state variables and updated their initialization
    var defaultLayerGridWidthInput by remember(currentDefaultNewLayerGridWidth) { mutableStateOf(currentDefaultNewLayerGridWidth.toString()) }
    var defaultLayerGridHeightInput by remember(currentDefaultNewLayerGridHeight) { mutableStateOf(currentDefaultNewLayerGridHeight.toString()) }
    var defaultLayerDimValidationError by remember { mutableStateOf<String?>(null) }

    var defaultTileSetWidthInput by remember(defaultNewTileSetWidth) { mutableStateOf(defaultNewTileSetWidth.toString()) }
    var defaultTileSetHeightInput by remember(defaultNewTileSetHeight) { mutableStateOf(defaultNewTileSetHeight.toString()) }
    var defaultTileSetDimValidationError by remember { mutableStateOf<String?>(null) }

    var mapWidthInput by remember(tileMap.mapWidth) { mutableStateOf(tileMap.mapWidth.toString()) }
    var mapHeightInput by remember(tileMap.mapHeight) { mutableStateOf(tileMap.mapHeight.toString()) }
    var mapDimValidationError by remember { mutableStateOf<String?>(null) }


    // FocusRequesters can keep similar names for now, or be renamed for clarity
    val defaultLayerWidthFR = remember { FocusRequester() } // Renamed from mapWidthFR
    val defaultLayerHeightFR = remember { FocusRequester() } // Renamed from mapHeightFR
    val setDefaultLayerGridFR = remember { FocusRequester() } // Renamed from resizeMapFR

    val defaultTileSetWidthFR = remember { FocusRequester() } // Was defaultTileWidthFR
    val defaultTileSetHeightFR = remember { FocusRequester() } // Was defaultTileHeightFR
    val setDefaultTileSetDimFR = remember { FocusRequester() } // Was setDefaultDimensionsFR

    val mapWidthFR = remember { FocusRequester() }
    val mapHeightFR = remember { FocusRequester() }
    val resizeMapFR = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        try {
            defaultLayerWidthFR.requestFocus() // Update to new FR name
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
            text = "Map Defaults", // Title adjusted
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // Section for Default New Layer Grid Dimensions
        Text(
            "Default New Layer Grid Size (Tiles):", // Label updated
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )
        OutlinedTextField(
            value = defaultLayerGridWidthInput,
            onValueChange = {
                defaultLayerGridWidthInput = it.filter { char -> char.isDigit() }
                defaultLayerDimValidationError = null
            },
            label = { Text("Default Layer Width (Tiles)") }, // Label updated
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = defaultLayerDimValidationError != null && "width" in defaultLayerDimValidationError!!.lowercase(),
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .focusRequester(defaultLayerWidthFR)
                .focusProperties {
                    next = defaultLayerHeightFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, null, defaultLayerHeightFR)
                }
        )
        OutlinedTextField(
            value = defaultLayerGridHeightInput,
            onValueChange = {
                defaultLayerGridHeightInput = it.filter { char -> char.isDigit() }
                defaultLayerDimValidationError = null
            },
            label = { Text("Default Layer Height (Tiles)") }, // Label updated
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            isError = defaultLayerDimValidationError != null && "height" in defaultLayerDimValidationError!!.lowercase(),
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .focusRequester(defaultLayerHeightFR)
                .focusProperties {
                    next = setDefaultLayerGridFR
                    previous = defaultLayerWidthFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, defaultLayerWidthFR, setDefaultLayerGridFR)
                }
        )
        defaultLayerDimValidationError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth()
            )
        }
        Button(
            onClick = {
                val newGridWidth = defaultLayerGridWidthInput.toIntOrNull()
                val newGridHeight = defaultLayerGridHeightInput.toIntOrNull()
                if (newGridWidth != null && newGridWidth > 0 && newGridHeight != null && newGridHeight > 0) {
                    defaultLayerDimValidationError = null
                    // Updated PropertyUpdateAction
                    onPropertyChanged(
                        PropertyUpdateAction.UpdateDefaultNewLayerGridDimensions(
                            newGridWidth,
                            newGridHeight
                        )
                    )
                } else {
                    var errorMsg = ""
                    if (newGridWidth == null || newGridWidth <= 0) errorMsg += "Invalid default width. "
                    if (newGridHeight == null || newGridHeight <= 0) errorMsg += "Invalid default height."
                    defaultLayerDimValidationError = errorMsg.trim()
                }
            },
            modifier = Modifier
                .padding(top = 8.dp, bottom = 16.dp)
                .fillMaxWidth()
                .focusRequester(setDefaultLayerGridFR)
                .focusProperties {
                    next = defaultTileSetWidthFR // Points to the next section
                    previous = defaultLayerHeightFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, defaultLayerHeightFR, defaultTileSetWidthFR)
                }
        ) {
            Text("Set Default Layer Grid") // Button text updated
        }

        // Section for Default New Tileset Dimensions (largely unchanged, but FR names updated)
        Text(
            "Default New Tileset Tile Size (Pixels):", // Label updated for clarity
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp, top = 8.dp)
        )
        OutlinedTextField(
            value = defaultTileSetWidthInput, // Renamed from defaultTileWidthInput
            onValueChange = {
                defaultTileSetWidthInput = it.filter { char -> char.isDigit() }
                defaultTileSetDimValidationError = null
            },
            label = { Text("Default Tile Width (px)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = defaultTileSetDimValidationError != null && "width" in defaultTileSetDimValidationError!!.lowercase(),
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .focusRequester(defaultTileSetWidthFR)
                .focusProperties {
                    next = defaultTileSetHeightFR
                    previous = setDefaultLayerGridFR // Previous is the "Set Default Layer Grid" button
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, setDefaultLayerGridFR, defaultTileSetHeightFR)
                }
        )
        OutlinedTextField(
            value = defaultTileSetHeightInput, // Renamed from defaultTileHeightInput
            onValueChange = {
                defaultTileSetHeightInput = it.filter { char -> char.isDigit() }
                defaultTileSetDimValidationError = null
            },
            label = { Text("Default Tile Height (px)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            isError = defaultTileSetDimValidationError != null && "height" in defaultTileSetDimValidationError!!.lowercase(),
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .focusRequester(defaultTileSetHeightFR)
                .focusProperties {
                    next = setDefaultTileSetDimFR
                    previous = defaultTileSetWidthFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, defaultTileSetWidthFR, setDefaultTileSetDimFR)
                }
        )
        defaultTileSetDimValidationError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth()
            )
        }
        Button(
            onClick = {
                val newDefaultWidth = defaultTileSetWidthInput.toIntOrNull()
                val newDefaultHeight = defaultTileSetHeightInput.toIntOrNull()
                if (newDefaultWidth != null && newDefaultWidth > 0 && newDefaultHeight != null && newDefaultHeight > 0) {
                    defaultTileSetDimValidationError = null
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
                    defaultTileSetDimValidationError = errorMsg.trim()
                }
            },
            modifier = Modifier
                .padding(top = 8.dp, bottom = 8.dp)
                .fillMaxWidth()
                .focusRequester(setDefaultTileSetDimFR)
                .focusProperties {
                    // next = ? // For now, assume it's the end of interactive elements in this form.
                    previous = defaultTileSetHeightFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, defaultTileSetHeightFR, null)
                }
        ) {
            Text("Set Default Tileset Tile Size") // Button text updated
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 16.dp),
            thickness = DividerDefaults.Thickness,
            color = DividerDefaults.color
        )

        Text(
            "Optimization",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Button(
            onClick = { onPropertyChanged(PropertyUpdateAction.OptimizeMap) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Optimize Map")
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 16.dp),
            thickness = DividerDefaults.Thickness,
            color = DividerDefaults.color
        )

        // --- NEW SECTION: Map Canvas Dimensions ---
        Text(
            "Map Canvas Size (Pixels):",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp, top = 8.dp)
        )
        OutlinedTextField(
            value = mapWidthInput,
            onValueChange = {
                mapWidthInput = it.filter { char -> char.isDigit() }
                mapDimValidationError = null
            },
            label = { Text("Canvas Width (px)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = mapDimValidationError != null && "width" in mapDimValidationError!!.lowercase(),
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .focusRequester(mapWidthFR)
                .focusProperties {
                    next = mapHeightFR
                    previous = setDefaultTileSetDimFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, setDefaultTileSetDimFR, mapHeightFR)
                }
        )
        OutlinedTextField(
            value = mapHeightInput,
            onValueChange = {
                mapHeightInput = it.filter { char -> char.isDigit() }
                mapDimValidationError = null
            },
            label = { Text("Canvas Height (px)") },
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
                val newWidth = mapWidthInput.toIntOrNull()
                val newHeight = mapHeightInput.toIntOrNull()
                if (newWidth != null && newWidth > 0 && newHeight != null && newHeight > 0) {
                    mapDimValidationError = null
                    onPropertyChanged(
                        PropertyUpdateAction.ResizeMap(
                            newHeight,
                            newWidth,
                        )
                    )
                } else {
                    var errorMsg = ""
                    if (newWidth == null || newWidth <= 0) errorMsg += "Invalid width. "
                    if (newHeight == null || newHeight <= 0) errorMsg += "Invalid height."
                    mapDimValidationError = errorMsg.trim()
                }
            },
            modifier = Modifier
                .padding(top = 8.dp, bottom = 8.dp)
                .fillMaxWidth()
                .focusRequester(resizeMapFR)
                .focusProperties {
                    // next = ? // Will point to the optimize button later.
                    previous = mapHeightFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    handleTabNavigation(keyEvent, mapHeightFR, null) // Next target TBD
                }
        ) {
            Text("Resize Map Canvas")
        }


        // Informational display (will be updated in a later step)
        Text(
            "Map Canvas: ${tileMap.mapWidth}px x ${tileMap.mapHeight}px",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // Text for "Current Base Grid" will be updated to "Default New Layer Grid"
        Text(
            "Default New Layer Grid: $currentDefaultNewLayerGridWidth tiles x $currentDefaultNewLayerGridHeight tiles", // Updated
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp) // Added top padding for consistency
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
        Text(
            "Default New Tileset Tile Size: ${defaultNewTileSetWidth}px x ${defaultNewTileSetHeight}px", // Updated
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

