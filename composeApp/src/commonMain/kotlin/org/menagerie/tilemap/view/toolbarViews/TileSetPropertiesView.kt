package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
// Remove onFocusChanged if no longer needed for other purposes, or keep if used elsewhere
// import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager // Import for clearing focus
import androidx.compose.ui.text.input.ImeAction // Import for ImeAction
import androidx.compose.foundation.text.KeyboardActions // Import for KeyboardActions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.TileShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TileSetPropertiesView(
    tileSet: TileSet,
    onPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedShape by remember(tileSet.id, tileSet.tileShape) { // Key by id for consistency
        mutableStateOf(tileSet.tileShape)
    }
    var squareSizeInput by remember(tileSet.id, tileSet.tileSize.width, tileSet.tileShape) { // Key by id
        mutableStateOf(
            if (tileSet.tileShape == TileShape.SQUARE) tileSet.tileSize.width.toString()
            else tileSet.tileSize.width.toString() // Default to width if not square initially
        )
    }
    var tileWidthInput by remember(tileSet.id, tileSet.tileSize.width, tileSet.tileShape) { // Key by id
        mutableStateOf(tileSet.tileSize.width.toString())
    }
    var tileHeightInput by remember(tileSet.id, tileSet.tileSize.height, tileSet.tileShape) { // Key by id
        mutableStateOf(tileSet.tileSize.height.toString())
    }
    var parseError by remember { mutableStateOf<String?>(null) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    var currentNameTfv by remember(tileSet.id, tileSet.name) {
        mutableStateOf(TextFieldValue(tileSet.name))
    }

    val focusManager = LocalFocusManager.current // Get FocusManager

    // Function to handle the name update logic
    val submitNameChange = {
        val newName = currentNameTfv.text.trim()
        if (newName.isNotBlank() && newName != tileSet.name) {
            onPropertyChanged(
                PropertyUpdateAction.UpdateTileSetName(
                    tileSetId = tileSet.id,
                    newName = newName
                )
            )
            // Optionally clear focus to signify completion and hide keyboard
            focusManager.clearFocus()
        } else if (newName.isBlank()) {
            // If the name is blank, revert to the original name
            // Or, you could show an error message instead/additionally
            currentNameTfv = TextFieldValue(tileSet.name)
            // Optionally clear focus
            focusManager.clearFocus()
        } else {
            // Name hasn't changed or only whitespace changed, just clear focus
            focusManager.clearFocus()
        }
    }

    LaunchedEffect(tileSet.id, tileSet.name, tileSet.tileSize, tileSet.tileShape) {
        // This ensures local state is correctly reset if the tileSet prop itself changes
        currentNameTfv = TextFieldValue(tileSet.name)
        selectedShape = tileSet.tileShape
        tileWidthInput = tileSet.tileSize.width.toString()
        tileHeightInput = tileSet.tileSize.height.toString()
        if (tileSet.tileShape == TileShape.SQUARE) {
            squareSizeInput = tileSet.tileSize.width.toString()
        }
        parseError = null // Clear parse error when tileSet changes
    }

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Tileset: ${tileSet.name}", // This will update when tileSet.name changes from ViewModel
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        OutlinedTextField(
            value = currentNameTfv,
            onValueChange = { textFieldValue ->
                currentNameTfv = textFieldValue
            },
            label = { Text("Name") },
            singleLine = true,
            keyboardOptions = KeyboardOptions.Default.copy(
                imeAction = ImeAction.Done // Show "Done" action on keyboard
            ),
            keyboardActions = KeyboardActions(
                onDone = { submitNameChange() } // Call submit logic on "Done"
            ),
            modifier = Modifier.fillMaxWidth()
            // Removed .onFocusChanged for the name field,
            // unless you still want to submit on focus lost as a fallback.
            // If you want both, you can add it back:
            // .onFocusChanged { focusState ->
            //     if (!focusState.isFocused) {
            //         // Check if the current text is different from tileSet.name before submitting
            //         // to avoid redundant submissions if Enter was already pressed.
            //         if (currentNameTfv.text.trim() != tileSet.name) {
            //             submitNameChange()
            //         }
            //     }
            // }
        )

        // Tile Shape Dropdown
        Text("Tile Shape:", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 16.dp))
        Spacer(modifier = Modifier.height(8.dp))
        ExposedDropdownMenuBox(
            expanded = dropdownExpanded,
            onExpandedChange = { dropdownExpanded = !dropdownExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = selectedShape.name,
                onValueChange = { /* Read only */ },
                readOnly = true,
                label = { Text("Shape") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = dropdownExpanded,
                onDismissRequest = { dropdownExpanded = false }
            ) {
                TileShape.values().forEach { shape ->
                    DropdownMenuItem(
                        text = { Text(shape.name) },
                        onClick = {
                            selectedShape = shape
                            dropdownExpanded = false
                            parseError = null
                            if (shape == TileShape.SQUARE) {
                                // When switching to SQUARE, sync squareSizeInput with current width,
                                // or if width is invalid, potentially with tileSet's current width.
                                val currentW = tileWidthInput.toIntOrNull()
                                squareSizeInput = if (currentW != null && currentW > 0) {
                                    tileWidthInput
                                } else {
                                    tileSet.tileSize.width.toString()
                                }
                            }
                        }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        Text("Define Tile Dimensions (pixels):", style = MaterialTheme.typography.labelLarge)
        Spacer(modifier = Modifier.height(8.dp))

        if (selectedShape == TileShape.SQUARE) {
            OutlinedTextField(
                value = squareSizeInput,
                onValueChange = {
                    val filteredInput = it.filter { char -> char.isDigit() }
                    squareSizeInput = filteredInput
                    // For SQUARE, tileWidthInput and tileHeightInput become slaves to squareSizeInput
                    // This ensures that if the user switches back to RECTANGLE, these fields
                    // have the last valid square size.
                    tileWidthInput = filteredInput
                    tileHeightInput = filteredInput
                    parseError = null
                },
                label = { Text("Size") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                isError = parseError != null,
                modifier = Modifier.fillMaxWidth()
            )
        } else { // RECTANGLE or other non-square shapes
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = tileWidthInput,
                    onValueChange = {
                        tileWidthInput = it.filter { char -> char.isDigit() }
                        parseError = null
                    },
                    label = { Text("Width") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = parseError != null,
                    modifier = Modifier.weight(1f).padding(end = 4.dp)
                )
                Text("x", modifier = Modifier.padding(horizontal = 4.dp))
                OutlinedTextField(
                    value = tileHeightInput,
                    onValueChange = {
                        tileHeightInput = it.filter { char -> char.isDigit() }
                        parseError = null
                    },
                    label = { Text("Height") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = parseError != null,
                    modifier = Modifier.weight(1f).padding(start = 4.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        parseError?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Button(
            onClick = {
                val finalWidthInput = if (selectedShape == TileShape.SQUARE) squareSizeInput else tileWidthInput
                val finalHeightInput = if (selectedShape == TileShape.SQUARE) squareSizeInput else tileHeightInput

                val newWidth = finalWidthInput.toIntOrNull()
                val newHeight = finalHeightInput.toIntOrNull()

                if (newWidth != null && newWidth > 0 && newHeight != null && newHeight > 0) {
                    parseError = null
                    onPropertyChanged(
                        PropertyUpdateAction.UpdateTileSetDimensions(
                            tileSetId = tileSet.id,
                            newTileWidth = newWidth,
                            newTileHeight = newHeight,
                            newShape = selectedShape
                        )
                    )
                } else {
                    parseError = "Dimensions must be positive numbers."
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Apply Dimensions")
        }

        Spacer(modifier = Modifier.height(16.dp))
        // Read-only info section
        Text(
            "Source: ${tileSet.sourceImage?.let { "Image (${it.width}x${it.height})" } ?: "None"}",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            "Current Tiles: ${tileSet.tiles.size} (${tileSet.columns} cols x ${tileSet.rows} rows)",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            "Current Tile Size: ${tileSet.tileSize.width}px x ${tileSet.tileSize.height}px (${tileSet.tileShape.name})",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
