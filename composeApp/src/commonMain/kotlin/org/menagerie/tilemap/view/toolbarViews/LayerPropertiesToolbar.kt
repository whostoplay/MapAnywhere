// File: org/menagerie/tilemap/view/toolbarViews/LayerPropertiesView.kt
package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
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
import org.menagerie.tilemap.model.MapLayer
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileShape


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayerPropertiesView(
    layer: MapLayer,
    onPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    mapWidth: Int,
    mapHeight: Int,
    modifier: Modifier = Modifier
) {
    var layerNameInput by remember(layer.id, layer.name) { mutableStateOf(layer.name) }
    var layerIsVisibleSwitch by remember(layer.id, layer.isVisible) { mutableStateOf(layer.isVisible) }

    // --- Tile Pixel Dimension States ---
    val currentTilePixelWidth = layer.tilePixelWidth
    val currentTilePixelHeight = layer.tilePixelHeight
    val currentTileShape = layer.tileShape

    var selectedTileShape by remember(layer.id, currentTileShape) {
        mutableStateOf(currentTileShape)
    }
    var tilePixelSquareSizeInput by remember(layer.id, currentTilePixelWidth) {
        mutableStateOf(currentTilePixelWidth.toString())
    }
    var tilePixelWidthInput by remember(layer.id, currentTilePixelWidth) {
        mutableStateOf(currentTilePixelWidth.toString())
    }
    var tilePixelHeightInput by remember(layer.id, currentTilePixelHeight) {
        mutableStateOf(currentTilePixelHeight.toString())
    }
    var tilePixelSizeValidationError by remember { mutableStateOf<String?>(null) }
    var tileShapeDropdownExpanded by remember { mutableStateOf(false) }

    // --- Layer Grid Dimension States ---
    val currentGridWidth = layer.layerGridWidth
    val currentGridHeight = layer.layerGridHeight
    var gridWidthInput by remember(layer.id, currentGridWidth) { mutableStateOf(currentGridWidth.toString()) }
    var gridHeightInput by remember(layer.id, currentGridHeight) { mutableStateOf(currentGridHeight.toString()) }
    var gridDimensionsValidationError by remember { mutableStateOf<String?>(null) }

    // --- Layer Offset States (New) ---
    val currentOffsetX = layer.offsetX
    val currentOffsetY = layer.offsetY
    var offsetXInput by remember(layer.id, currentOffsetX) { mutableStateOf(currentOffsetX.toString()) }
    var offsetYInput by remember(layer.id, currentOffsetY) { mutableStateOf(currentOffsetY.toString()) }
    var offsetValidationError by remember { mutableStateOf<String?>(null) }


    // --- Focus Requesters ---
    val layerNameFR = remember { FocusRequester() }
    val visibilitySwitchFR = remember { FocusRequester() }
    val gridWidthFR = remember { FocusRequester() }
    val gridHeightFR = remember { FocusRequester() }
    val applyGridSizeFR = remember { FocusRequester() }
    val tileShapeDropdownFR = remember { FocusRequester() }
    val tilePixelSizeOrWidthFR = remember { FocusRequester() } // For square size OR rectangle width
    val tilePixelHeightFR = remember { FocusRequester() }      // For rectangle height
    val applyTilePixelSizeFR = remember { FocusRequester() }
    val firstFocusTarget = layerNameFR
    val offsetXFR = remember { FocusRequester() }
    val offsetYFR = remember { FocusRequester() }
    val applyOffsetFR = remember { FocusRequester() }

    // This LaunchedEffect synchronizes the local UI state if the 'layer' prop changes from outside
    LaunchedEffect(
        layer.id,
        layer.name,
        layer.isVisible,
        currentTilePixelWidth,
        currentTilePixelHeight,
        currentTileShape,
        currentGridWidth,
        currentGridHeight,
        currentOffsetX, // Add currentOffsetX
        currentOffsetY  // Add currentOffsetY
    ) {
        layerNameInput = layer.name
        layerIsVisibleSwitch = layer.isVisible

        selectedTileShape = currentTileShape
        tilePixelWidthInput = currentTilePixelWidth.toString()
        tilePixelHeightInput = currentTilePixelHeight.toString()
        if (currentTileShape == TileShape.SQUARE) {
            tilePixelSquareSizeInput = currentTilePixelWidth.toString()
        }
        tilePixelSizeValidationError = null

        gridWidthInput = currentGridWidth.toString()
        gridHeightInput = currentGridHeight.toString()
        gridDimensionsValidationError = null

        // Add reset for offset states
        offsetXInput = currentOffsetX.toString()
        offsetYInput = currentOffsetY.toString()
        offsetValidationError = null
    }




    LaunchedEffect(Unit) { // Request initial focus
        try {
            firstFocusTarget.requestFocus()
        } catch (e: Exception) {
            println("LayerPropertiesView: Error during initial requestFocus: ${e.message}")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = "Layer: ${layer.name}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp).align(Alignment.CenterHorizontally)
        )

        OutlinedTextField(
            value = layerNameInput,
            onValueChange = {
                layerNameInput = it
                onPropertyChanged(
                    PropertyUpdateAction.UpdateLayerName(
                        layerId = layer.id,
                        newName = it
                    )
                )
            },
            label = { Text("Name") },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(layerNameFR)
                .focusProperties {
                    next = visibilitySwitchFR
                    // previous will be handled by applyTilePixelSizeFR's next property
                }
                .onPreviewKeyEvent { handleTabNavigation(it, applyTilePixelSizeFR, visibilitySwitchFR) }, // Loop from last field
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "Visible",
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Switch(
                checked = layerIsVisibleSwitch,
                onCheckedChange = {
                    layerIsVisibleSwitch = it
                    onPropertyChanged(
                        PropertyUpdateAction.UpdateLayerVisibility(
                            layerId = layer.id,
                            isVisible = it
                        )
                    )
                },
                modifier = Modifier
                    .focusRequester(visibilitySwitchFR)
                    .focusProperties {
                        previous = layerNameFR
                        next = gridWidthFR // Next is the new Grid Width field
                    }
                    .onPreviewKeyEvent { handleTabNavigation(it, layerNameFR, gridWidthFR) }
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 16.dp),
            thickness = DividerDefaults.Thickness,
        )

        // --- Layer Grid Dimensions Section ---
        Text(
            "Layer Grid Dimensions (tiles):",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            OutlinedTextField(
                value = gridWidthInput,
                onValueChange = {
                    gridWidthInput = it.filter { char -> char.isDigit() }
                    gridDimensionsValidationError = null
                },
                label = { Text("Grid Width") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                isError = gridDimensionsValidationError != null,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp)
                    .focusRequester(gridWidthFR)
                    .focusProperties {
                        previous = visibilitySwitchFR
                        next = gridHeightFR
                    }
                    .onPreviewKeyEvent { handleTabNavigation(it, visibilitySwitchFR, gridHeightFR) }
            )
            Text("x", modifier = Modifier.padding(horizontal = 4.dp))
            OutlinedTextField(
                value = gridHeightInput,
                onValueChange = {
                    gridHeightInput = it.filter { char -> char.isDigit() }
                    gridDimensionsValidationError = null
                },
                label = { Text("Grid Height") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                isError = gridDimensionsValidationError != null,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp)
                    .focusRequester(gridHeightFR)
                    .focusProperties {
                        previous = gridWidthFR
                        next = applyGridSizeFR
                    }
                    .onPreviewKeyEvent { handleTabNavigation(it, gridWidthFR, applyGridSizeFR) }
            )
        }
        gridDimensionsValidationError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp).fillMaxWidth()
            )
        }
        Button(
            onClick = {
                val newGridWidth = gridWidthInput.toIntOrNull()
                val newGridHeight = gridHeightInput.toIntOrNull()

                if (newGridWidth != null && newGridWidth > 0 && newGridHeight != null && newGridHeight > 0) {
                    val newLayerPixelWidth = newGridWidth * layer.tilePixelWidth
                    val newLayerPixelHeight = newGridHeight * layer.tilePixelHeight

                    if ((layer.offsetX + newLayerPixelWidth) > mapWidth || (layer.offsetY + newLayerPixelHeight) > mapHeight) {
                        gridDimensionsValidationError = "Layer would exceed map boundaries."
                    } else {
                        gridDimensionsValidationError = null
                        onPropertyChanged(
                            PropertyUpdateAction.UpdateLayerGridSize(
                                layerId = layer.id,
                                newGridWidth = newGridWidth,
                                newGridHeight = newGridHeight
                            )
                        )
                    }
                } else {
                    gridDimensionsValidationError = "Grid dimensions must be positive numbers."
                }
            },
            modifier = Modifier
                .padding(top = 8.dp, bottom = 8.dp)
                .fillMaxWidth()
                .focusRequester(applyGridSizeFR)
                .focusProperties {
                    previous = gridHeightFR
                    next = offsetXFR // Next is the Tile Shape dropdown
                }
                .onPreviewKeyEvent { handleTabNavigation(it, gridHeightFR, tileShapeDropdownFR) }
        ) {
            Icon(Icons.Filled.Done, contentDescription = "Apply Grid Dimensions")
            Spacer(Modifier.width(8.dp))
            Text("Apply Grid Dimensions")
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 16.dp),
            thickness = DividerDefaults.Thickness,
            color = DividerDefaults.color
        )
        // --- End of Layer Grid Dimensions Section ---

        // --- Layer Offset Section ---
        Text(
            "Layer Offset (pixels):",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            OutlinedTextField(
                value = offsetXInput,
                onValueChange = {
                    offsetXInput = it.filter { char -> char.isDigit() || char == '-' }
                    offsetValidationError = null
                },
                label = { Text("Offset X") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                isError = offsetValidationError != null,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp)
                    .focusRequester(offsetXFR)
                    .focusProperties {
                        previous = applyGridSizeFR
                        next = offsetYFR
                    }
                    .onPreviewKeyEvent { handleTabNavigation(it, applyGridSizeFR, offsetYFR) }
            )
            Text("x", modifier = Modifier.padding(horizontal = 4.dp))
            OutlinedTextField(
                value = offsetYInput,
                onValueChange = {
                    offsetYInput = it.filter { char -> char.isDigit() || char == '-' }
                    offsetValidationError = null
                },
                label = { Text("Offset Y") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                isError = offsetValidationError != null,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp)
                    .focusRequester(offsetYFR)
                    .focusProperties {
                        previous = offsetXFR
                        next = applyOffsetFR
                    }
                    .onPreviewKeyEvent { handleTabNavigation(it, offsetXFR, applyOffsetFR) }
            )
        }
        offsetValidationError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp).fillMaxWidth()
            )
        }
        Button(
            onClick = {
                val newOffsetX = offsetXInput.toIntOrNull()
                val newOffsetY = offsetYInput.toIntOrNull()

                // Calculate layer pixel dimensions. These are calculated properties on MapLayer.
                val layerPixelWidth = layer.layerGridWidth * layer.tilePixelWidth
                val layerPixelHeight = layer.layerGridHeight * layer.tilePixelHeight

                when {
                    newOffsetX == null || newOffsetY == null -> {
                        offsetValidationError = "Offsets must be valid integer numbers."
                    }
                    newOffsetX < 0 || newOffsetY < 0 -> {
                        offsetValidationError = "Offsets cannot be negative."
                    }
                    // Use mapWidth and mapHeight for validation
                    (newOffsetX + layerPixelWidth) > mapWidth -> {
                        offsetValidationError = "Layer exceeds map's right boundary."
                    }
                    (newOffsetY + layerPixelHeight) > mapHeight -> {
                        offsetValidationError = "Layer exceeds map's bottom boundary."
                    }
                    else -> {
                        offsetValidationError = null
                        onPropertyChanged(
                            PropertyUpdateAction.UpdateLayerOffset(
                                layerId = layer.id,
                                newOffsetX = newOffsetX,
                                newOffsetY = newOffsetY
                            )
                        )
                    }
                }
            },
            modifier = Modifier
                .padding(top = 8.dp, bottom = 8.dp)
                .fillMaxWidth()
                .focusRequester(applyOffsetFR)
                .focusProperties {
                    previous = offsetYFR
                    next = tileShapeDropdownFR
                }
                .onPreviewKeyEvent { handleTabNavigation(it, offsetYFR, tileShapeDropdownFR) }
        ) {
            Icon(Icons.Filled.Done, contentDescription = "Apply Layer Offset")
            Spacer(Modifier.width(8.dp))
            Text("Apply Layer Offset")
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 16.dp),
            thickness = DividerDefaults.Thickness,
            color = DividerDefaults.color
        )
        // --- End of Layer Offset Section ---


        Text(
            "Tile Pixel Dimensions:",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )
        ExposedDropdownMenuBox(
            expanded = tileShapeDropdownExpanded,
            onExpandedChange = { tileShapeDropdownExpanded = !tileShapeDropdownExpanded },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            OutlinedTextField(
                value = selectedTileShape.name,
                onValueChange = {}, // Read-only
                readOnly = true,
                label = { Text("Tile Shape") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tileShapeDropdownExpanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(tileShapeDropdownFR)
                    .focusProperties {
                        previous = applyGridSizeFR // Previous is Apply Grid Size button
                        next = tilePixelSizeOrWidthFR
                    }
                    .onPreviewKeyEvent { keyEvent ->
                        handleTabNavigation(keyEvent, applyGridSizeFR, tilePixelSizeOrWidthFR)
                    }
            )
            ExposedDropdownMenu(
                expanded = tileShapeDropdownExpanded,
                onDismissRequest = { tileShapeDropdownExpanded = false }
            ) {
                TileShape.entries.forEach { shape ->
                    DropdownMenuItem(
                        text = { Text(shape.name) },
                        onClick = {
                            selectedTileShape = shape
                            tileShapeDropdownExpanded = false
                            tilePixelSizeValidationError = null
                            if (shape == TileShape.SQUARE && tilePixelWidthInput.isNotBlank()) {
                                tilePixelSquareSizeInput = tilePixelWidthInput
                            }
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
                label = { Text("Pixel Size (Square)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                isError = tilePixelSizeValidationError != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .focusRequester(tilePixelSizeOrWidthFR)
                    .focusProperties {
                        previous = tileShapeDropdownFR
                        next = applyTilePixelSizeFR
                    }
                    .onPreviewKeyEvent { keyEvent ->
                        handleTabNavigation(keyEvent, tileShapeDropdownFR, applyTilePixelSizeFR)
                    }
            )
        } else { // RECTANGLE or other non-square shapes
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
                        .focusRequester(tilePixelSizeOrWidthFR)
                        .focusProperties {
                            previous = tileShapeDropdownFR
                            next = tilePixelHeightFR
                        }
                        .onPreviewKeyEvent { keyEvent ->
                            handleTabNavigation(keyEvent, tileShapeDropdownFR, tilePixelHeightFR)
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
                            previous = tilePixelSizeOrWidthFR
                            next = applyTilePixelSizeFR
                        }
                        .onPreviewKeyEvent { keyEvent ->
                            handleTabNavigation(keyEvent, tilePixelSizeOrWidthFR, applyTilePixelSizeFR)
                        }
                )
            }
        }

        tilePixelSizeValidationError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp).fillMaxWidth()
            )
        }

        Button(
            onClick = {
                val finalWidthInput = if (selectedTileShape == TileShape.SQUARE) tilePixelSquareSizeInput else tilePixelWidthInput
                val finalHeightInput = if (selectedTileShape == TileShape.SQUARE) tilePixelSquareSizeInput else tilePixelHeightInput

                val newPixelWidth = finalWidthInput.toIntOrNull()
                val newPixelHeight = finalHeightInput.toIntOrNull()

                if (newPixelWidth != null && newPixelWidth > 0 && newPixelHeight != null && newPixelHeight > 0) {
                    val newLayerPixelWidth = layer.layerGridWidth * newPixelWidth
                    val newLayerPixelHeight = layer.layerGridHeight * newPixelHeight

                    if ((layer.offsetX + newLayerPixelWidth) > mapWidth || (layer.offsetY + newLayerPixelHeight) > mapHeight) {
                        tilePixelSizeValidationError = "Layer would exceed map boundaries."
                    } else {
                        tilePixelSizeValidationError = null
                        onPropertyChanged(
                            PropertyUpdateAction.UpdateLayerTilePixelSize(
                                layerId = layer.id,
                                newTileWidthPx = newPixelWidth,
                                newTileHeightPx = newPixelHeight,
                                intendedShape = selectedTileShape
                            )
                        )
                    }
                } else {
                    tilePixelSizeValidationError = "Tile pixel dimensions must be positive numbers."
                }
            },
            modifier = Modifier
                .padding(top = 8.dp, bottom = 8.dp)
                .fillMaxWidth()
                .focusRequester(applyTilePixelSizeFR)
                .focusProperties {
                    next = layerNameFR // Loop back to the top
                    previous = if (selectedTileShape == TileShape.SQUARE) tilePixelSizeOrWidthFR else tilePixelHeightFR
                }
                .onPreviewKeyEvent { keyEvent ->
                    val previousFocusTarget = if (selectedTileShape == TileShape.SQUARE) {
                        tilePixelSizeOrWidthFR
                    } else {
                        tilePixelHeightFR
                    }
                    handleTabNavigation(keyEvent, previousFocusTarget, layerNameFR)
                }
        ) {
            Text("Apply Tile Dimensions")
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
            modifier = Modifier.padding(bottom = 8.dp).align(Alignment.CenterHorizontally)
        )
        Button(
            onClick = { onPropertyChanged(PropertyUpdateAction.OptimizeLayer) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Optimize Layer")
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 16.dp),
            thickness = DividerDefaults.Thickness,
            color = DividerDefaults.color
        )

        Text(
            "Layer ID: ${layer.id}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Layer Grid: ${layer.layerGridWidth}x${layer.layerGridHeight} tiles",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "Actual Tile Size: ${layer.tilePixelWidth}x${layer.tilePixelHeight}px (${layer.tileShape.name})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Handles Tab and Shift+Tab navigation between focus requesters.
 */
internal fun handleTabNavigation(
    keyEvent: KeyEvent,
    previousFocusRequester: FocusRequester,
    nextFocusRequester: FocusRequester
): Boolean {
    if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.Tab) {
        if (keyEvent.isShiftPressed) {
            previousFocusRequester.requestFocus()
        } else {
            nextFocusRequester.requestFocus()
        }
        return true // Consume the event
    }
    return false // Do not consume
}
