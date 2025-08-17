// File: org/menagerie/tilemap/view/toolbarViews/LayerPropertiesView.kt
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
import org.menagerie.tilemap.model.MapLayer
import org.menagerie.tilemap.model.PropertyUpdateAction // Ensure this is imported
import org.menagerie.tilemap.model.TileShape
// import org.menagerie.tilemap.model.DEFAULT_TILE_PIXEL_WIDTH // Not used
// import org.menagerie.tilemap.model.DEFAULT_TILE_PIXEL_HEIGHT // Not used

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayerPropertiesView(
    layer: MapLayer,
    onPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    modifier: Modifier = Modifier
) {
    // Local states for UI elements, initialized from the layer prop
    // These allow immediate UI feedback and debounce/onLostFocus updates if needed.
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

    // --- Focus Requesters ---
    val layerNameFR = remember { FocusRequester() }
    val visibilitySwitchFR = remember { FocusRequester() }
    val tileShapeDropdownFR = remember { FocusRequester() }
    val tilePixelSizeOrWidthFR = remember { FocusRequester() }
    val tilePixelHeightFR = remember { FocusRequester() }
    val applyTilePixelSizeFR = remember { FocusRequester() }
    val firstFocusTarget = layerNameFR

    // This LaunchedEffect synchronizes the local UI state if the 'layer' prop changes from outside
    LaunchedEffect(
        layer.id,
        layer.name,
        layer.isVisible,
        currentTilePixelWidth,
        currentTilePixelHeight,
        currentTileShape
    ) {
        layerNameInput = layer.name
        layerIsVisibleSwitch = layer.isVisible

        selectedTileShape = currentTileShape
        tilePixelWidthInput = currentTilePixelWidth.toString()
        tilePixelHeightInput = currentTilePixelHeight.toString()
        if (currentTileShape == TileShape.SQUARE) {
            tilePixelSquareSizeInput = currentTilePixelWidth.toString()
        }
        tilePixelSizeValidationError = null // Reset validation error on layer change
    }

    LaunchedEffect(Unit) { // Request initial focus
        try {
            firstFocusTarget.requestFocus()
        } catch (e: Exception) {
            // Handle or log focus request error if necessary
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
            text = "Layer: ${layer.name}", // Display current name from layer prop
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp).align(Alignment.CenterHorizontally)
        )

        OutlinedTextField(
            value = layerNameInput, // Bind to local state
            onValueChange = {
                layerNameInput = it // Update local state for immediate UI feedback
                onPropertyChanged(
                    PropertyUpdateAction.UpdateLayerName( // USE SPECIFIC ACTION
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
                }
                .onPreviewKeyEvent { handleTabNavigation(it, applyTilePixelSizeFR, visibilitySwitchFR) },
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
            // The Row itself doesn't need to be focusable if the Switch is the primary target.
            // If the Row were focusable, its onPreviewKeyEvent would also need careful handling.
        ) {
            Text("Visible", modifier = Modifier.weight(1f))
            Switch(
                checked = layerIsVisibleSwitch, // Bind to local state
                onCheckedChange = {
                    layerIsVisibleSwitch = it // Update local state for immediate UI feedback
                    onPropertyChanged(
                        PropertyUpdateAction.UpdateLayerVisibility( // USE SPECIFIC ACTION
                            layerId = layer.id,
                            isVisible = it
                        )
                    )
                },
                modifier = Modifier
                    .focusRequester(visibilitySwitchFR) // Switch is the focus target
                    .focusProperties {
                        previous = layerNameFR
                        next = tileShapeDropdownFR
                    }
                    .onPreviewKeyEvent { handleTabNavigation(it, layerNameFR, tileShapeDropdownFR) }
            )
        }

        Divider(modifier = Modifier.padding(vertical = 16.dp))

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
                    .menuAnchor()
                    .fillMaxWidth()
                    .focusRequester(tileShapeDropdownFR)
                    .focusProperties {
                        next = tilePixelSizeOrWidthFR
                        previous = visibilitySwitchFR
                    }
                    .onPreviewKeyEvent { keyEvent ->
                        handleTabNavigation(keyEvent, visibilitySwitchFR, tilePixelSizeOrWidthFR)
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
                            // If shape changes to SQUARE, and width was set, sync square size input
                            if (shape == TileShape.SQUARE && tilePixelWidthInput.isNotBlank()) {
                                tilePixelSquareSizeInput = tilePixelWidthInput
                            }
                            // Attempt to focus the next relevant field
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
                    // When square size changes, both width and height inputs (though hidden) are conceptually the same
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
                    .focusRequester(tilePixelSizeOrWidthFR) // This field is for square size or width
                    .focusProperties {
                        next = applyTilePixelSizeFR
                        previous = tileShapeDropdownFR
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
                        .focusRequester(tilePixelSizeOrWidthFR) // This field is for width
                        .focusProperties {
                            next = tilePixelHeightFR
                            previous = tileShapeDropdownFR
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
                            next = applyTilePixelSizeFR
                            previous = tilePixelSizeOrWidthFR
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
                // Determine which input fields to use based on the selected shape
                val finalWidthInput = if (selectedTileShape == TileShape.SQUARE) tilePixelSquareSizeInput else tilePixelWidthInput
                val finalHeightInput = if (selectedTileShape == TileShape.SQUARE) tilePixelSquareSizeInput else tilePixelHeightInput

                val newPixelWidth = finalWidthInput.toIntOrNull()
                val newPixelHeight = finalHeightInput.toIntOrNull()

                if (newPixelWidth != null && newPixelWidth > 0 && newPixelHeight != null && newPixelHeight > 0) {
                    tilePixelSizeValidationError = null
                    onPropertyChanged(
                        PropertyUpdateAction.UpdateLayerTilePixelSize( // Use the specific action
                            layerId = layer.id,
                            newTileWidthPx = newPixelWidth,
                            newTileHeightPx = newPixelHeight,
                            intendedShape = selectedTileShape // Pass the currently selected shape in the UI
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

        Divider(modifier = Modifier.padding(vertical = 16.dp))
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
