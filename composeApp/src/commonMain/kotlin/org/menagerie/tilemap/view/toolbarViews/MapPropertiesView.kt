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
import org.menagerie.tilemap.model.TileShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapPropertiesView(
    tileMap: TileMap,
    onPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    modifier: Modifier = Modifier
) {
    // --- States for Map Dimensions (in tiles) ---
    var mapTilesWidthInput by remember(tileMap.mapWidth) { mutableStateOf(tileMap.mapWidth.toString()) }
    var mapTilesHeightInput by remember(tileMap.mapHeight) { mutableStateOf(tileMap.mapHeight.toString()) }
    var mapDimValidationError by remember { mutableStateOf<String?>(null) }

    // --- States for Tile Pixel Dimensions ---
    var selectedTileShape by remember(tileMap.tileWidthPx, tileMap.tileHeightPx) {
        mutableStateOf(
            if (tileMap.tileWidthPx == tileMap.tileHeightPx) TileShape.SQUARE else TileShape.RECTANGLE
        )
    }
    var tilePixelSquareSizeInput by remember(tileMap.tileWidthPx) {
        mutableStateOf(tileMap.tileWidthPx.toString())
    }
    var tilePixelWidthInput by remember(tileMap.tileWidthPx) {
        mutableStateOf(tileMap.tileWidthPx.toString())
    }
    var tilePixelHeightInput by remember(tileMap.tileHeightPx) {
        mutableStateOf(tileMap.tileHeightPx.toString())
    }
    var tilePixelSizeValidationError by remember { mutableStateOf<String?>(null) }
    var tileShapeDropdownExpanded by remember { mutableStateOf(false) }

    // --- FocusRequesters ---
    val mapWidthFR = remember { FocusRequester() }
    val mapHeightFR = remember { FocusRequester() }
    val resizeMapFR = remember { FocusRequester() }
    val tileShapeDropdownFR = remember { FocusRequester() } // For the dropdown's text field
    val tilePixelSizeOrWidthFR = remember { FocusRequester() } // Used for Square Size OR Rectangle Width
    val tilePixelHeightFR = remember { FocusRequester() } // Used for Rectangle Height
    val applyTilePixelSizeFR = remember { FocusRequester() }

    LaunchedEffect(tileMap.mapWidth, tileMap.mapHeight, tileMap.tileWidthPx, tileMap.tileHeightPx) {
        mapTilesWidthInput = tileMap.mapWidth.toString()
        mapTilesHeightInput = tileMap.mapHeight.toString()
        mapDimValidationError = null

        val currentShape = if (tileMap.tileWidthPx == tileMap.tileHeightPx) TileShape.SQUARE else TileShape.RECTANGLE
        selectedTileShape = currentShape
        tilePixelWidthInput = tileMap.tileWidthPx.toString()
        tilePixelHeightInput = tileMap.tileHeightPx.toString()
        if (currentShape == TileShape.SQUARE) {
            tilePixelSquareSizeInput = tileMap.tileWidthPx.toString()
        }
        tilePixelSizeValidationError = null

        try {
            mapWidthFR.requestFocus()
        } catch (e: Exception) {
            println("MapPropertiesView: Error during requestFocus for map width: ${e.message}")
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

        // --- Section: Map Dimensions (Tiles) ---
        Text(
            "Map Dimensions (Number of Tiles):",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )
        OutlinedTextField(
            value = mapTilesWidthInput,
            onValueChange = {
                mapTilesWidthInput = it.filter { char -> char.isDigit() }
                mapDimValidationError = null
            },
            label = { Text("Width in Tiles") },
            singleLine = true,
            isError = mapDimValidationError != null && "width" in mapDimValidationError!!.lowercase(),
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .focusRequester(mapWidthFR)
                .focusProperties {
                    next = mapHeightFR
                    previous = applyTilePixelSizeFR // Loop back from the end
                }
                .onPreviewKeyEvent { event ->
                    handleTabNavigation(event, applyTilePixelSizeFR, mapHeightFR)
                }
        )
        OutlinedTextField(
            value = mapTilesHeightInput,
            onValueChange = {
                mapTilesHeightInput = it.filter { char -> char.isDigit() }
                mapDimValidationError = null
            },
            label = { Text("Height in Tiles") },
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
                .onPreviewKeyEvent { event ->
                    handleTabNavigation(event, mapWidthFR, resizeMapFR)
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
                    if (newWidth == null || newWidth <= 0) errorMsg += "Invalid map width. "
                    if (newHeight == null || newHeight <= 0) errorMsg += "Invalid map height."
                    mapDimValidationError = errorMsg.trim()
                }
            },
            modifier = Modifier
                .padding(top = 8.dp, bottom = 8.dp)
                .fillMaxWidth()
                .focusRequester(resizeMapFR)
                .focusProperties {
                    next = tileShapeDropdownFR // Next is the tile shape dropdown
                    previous = mapHeightFR
                }
                .onPreviewKeyEvent { event ->
                    handleTabNavigation(event, mapHeightFR, tileShapeDropdownFR)
                }
        ) {
            Text("Resize Map (Number of Tiles)")
        }

        Divider(modifier = Modifier.padding(vertical = 16.dp))

        // --- Section: Tile Pixel Dimensions ---
        Text(
            "Default Tile Pixel Dimensions:",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )
        ExposedDropdownMenuBox( // This whole box is conceptually one focus target
            expanded = tileShapeDropdownExpanded,
            onExpandedChange = { tileShapeDropdownExpanded = !tileShapeDropdownExpanded },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            OutlinedTextField( // This is what actually receives focus for the dropdown
                value = selectedTileShape.name,
                onValueChange = {}, // Read-only, selection changes menu
                readOnly = true,
                label = { Text("Tile Shape") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tileShapeDropdownExpanded) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
                    .focusRequester(tileShapeDropdownFR)
                    .focusProperties {
                        next = tilePixelSizeOrWidthFR // Next is the size/width input
                        previous = resizeMapFR
                    }
                    .onPreviewKeyEvent { event ->
                        // Allow default Tab behavior to open/close dropdown if focused,
                        // otherwise, navigate.
                        // This might need more nuanced handling for dropdowns.
                        // For simplicity, direct navigation.
                        handleTabNavigation(event, resizeMapFR, tilePixelSizeOrWidthFR)
                    }
            )
            ExposedDropdownMenu(
                expanded = tileShapeDropdownExpanded,
                onDismissRequest = { tileShapeDropdownExpanded = false }
            ) {
                TileShape.values().forEach { shape ->
                    DropdownMenuItem(
                        text = { Text(shape.name) },
                        onClick = {
                            selectedTileShape = shape
                            tileShapeDropdownExpanded = false
                            tilePixelSizeValidationError = null
                            if (shape == TileShape.SQUARE) {
                                tilePixelSquareSizeInput = tilePixelWidthInput
                            }
                            // After selection, move focus to the next logical field
                            tilePixelSizeOrWidthFR.requestFocus()
                        }
                    )
                }
            }
        }

        if (selectedTileShape == TileShape.SQUARE) {
            OutlinedTextField(
                value = tilePixelSquareSizeInput,
                onValueChange = {
                    val filteredInput = it.filter { char -> char.isDigit() }
                    tilePixelSquareSizeInput = filteredInput
                    tilePixelWidthInput = filteredInput
                    tilePixelHeightInput = filteredInput
                    tilePixelSizeValidationError = null
                },
                label = { Text("Pixel Size") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                isError = tilePixelSizeValidationError != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .focusRequester(tilePixelSizeOrWidthFR)
                    .focusProperties {
                        next = applyTilePixelSizeFR // Square goes directly to apply button
                        previous = tileShapeDropdownFR
                    }
                    .onPreviewKeyEvent { event ->
                        handleTabNavigation(event, tileShapeDropdownFR, applyTilePixelSizeFR)
                    }
            )
        } else { // RECTANGLE
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                OutlinedTextField(
                    value = tilePixelWidthInput,
                    onValueChange = {
                        tilePixelWidthInput = it.filter { char -> char.isDigit() }
                        tilePixelSizeValidationError = null
                    },
                    label = { Text("Pixel Width") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = tilePixelSizeValidationError != null,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 4.dp)
                        .focusRequester(tilePixelSizeOrWidthFR) // Same requester as square's size
                        .focusProperties {
                            next = tilePixelHeightFR // Rectangle width goes to height
                            previous = tileShapeDropdownFR
                        }
                        .onPreviewKeyEvent { event ->
                            handleTabNavigation(event, tileShapeDropdownFR, tilePixelHeightFR)
                        }
                )
                Text("x", modifier = Modifier.padding(horizontal = 4.dp))
                OutlinedTextField(
                    value = tilePixelHeightInput,
                    onValueChange = {
                        tilePixelHeightInput = it.filter { char -> char.isDigit() }
                        tilePixelSizeValidationError = null
                    },
                    label = { Text("Pixel Height") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = tilePixelSizeValidationError != null,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp)
                        .focusRequester(tilePixelHeightFR)
                        .focusProperties {
                            next = applyTilePixelSizeFR // Height goes to apply button
                            previous = tilePixelSizeOrWidthFR
                        }
                        .onPreviewKeyEvent { event ->
                            handleTabNavigation(event, tilePixelSizeOrWidthFR, applyTilePixelSizeFR)
                        }
                )
            }
        }
        tilePixelSizeValidationError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth()
            )
        }
        Button(
            onClick = {
                val finalWidthInput = if (selectedTileShape == TileShape.SQUARE) tilePixelSquareSizeInput else tilePixelWidthInput
                val finalHeightInput = if (selectedTileShape == TileShape.SQUARE) tilePixelSquareSizeInput else tilePixelHeightInput

                val newPixelWidth = finalWidthInput.toIntOrNull()
                val newPixelHeight = finalHeightInput.toIntOrNull()

                if (newPixelWidth != null && newPixelWidth > 0 && newPixelHeight != null && newPixelHeight > 0) {
                    tilePixelSizeValidationError = null
                    onPropertyChanged(
                        PropertyUpdateAction.UpdateMapTilePixelSize(
                            newTileWidthPx = newPixelWidth,
                            newTileHeightPx = newPixelHeight,
                            intendedShape = selectedTileShape
                        )
                    )
                } else {
                    tilePixelSizeValidationError = "Tile pixel dimensions must be positive numbers."
                }
            },
            modifier = Modifier
                .padding(top = 8.dp, bottom = 8.dp)
                .fillMaxWidth()
                .focusRequester(applyTilePixelSizeFR)
                .focusProperties {
                    next = mapWidthFR // Loop back to the very first input
                    previous = if (selectedTileShape == TileShape.SQUARE) tilePixelSizeOrWidthFR else tilePixelHeightFR
                }
                .onPreviewKeyEvent { event ->
                    handleTabNavigation(
                        event,
                        if (selectedTileShape == TileShape.SQUARE) tilePixelSizeOrWidthFR else tilePixelHeightFR,
                        mapWidthFR
                    )
                }
        ) {
            Text("Apply Tile Pixel Dimensions")
        }

        Spacer(Modifier.height(16.dp))
        Text(
            "Current Map: ${tileMap.mapWidth} tiles wide x ${tileMap.mapHeight} tiles high",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            "Current Tile Pixels: ${tileMap.tileWidthPx}px wide x ${tileMap.tileHeightPx}px high " +
                    "(${if (tileMap.tileWidthPx == tileMap.tileHeightPx) TileShape.SQUARE.name else TileShape.RECTANGLE.name})",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

// Keep your existing helper function
fun handleTabNavigation(
    event: KeyEvent,
    previousRequester: FocusRequester?,
    nextRequester: FocusRequester?
): Boolean {
    if (event.key == Key.Tab && event.type == KeyEventType.KeyDown) {
        if (event.isShiftPressed) {
            previousRequester?.requestFocus()
        } else {
            nextRequester?.requestFocus()
        }
        return true // Consume the event
    }
    return false // Do not consume other events
}
