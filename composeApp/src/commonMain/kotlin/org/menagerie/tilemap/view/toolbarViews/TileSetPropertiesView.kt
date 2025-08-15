package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileSet
import org.menagerie.tilemap.model.TileShape // Import the new enum

@OptIn(ExperimentalMaterial3Api::class) // Needed for ExposedDropdownMenuBox
@Composable
fun TileSetPropertiesView(
    tileSet: TileSet,
    onPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedShape by remember(tileSet.name, tileSet.tileShape) {
        mutableStateOf(tileSet.tileShape)
    }
    // For SQUARE shape, this will represent both width and height
    var squareSizeInput by remember(tileSet.name, tileSet.tileSize.width) {
        mutableStateOf(tileSet.tileSize.width.toString())
    }
    var tileWidthInput by remember(tileSet.name, tileSet.tileSize.width) {
        mutableStateOf(tileSet.tileSize.width.toString())
    }
    var tileHeightInput by remember(tileSet.name, tileSet.tileSize.height) {
        mutableStateOf(tileSet.tileSize.height.toString())
    }
    var parseError by remember { mutableStateOf<String?>(null) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(tileSet.name, tileSet.tileSize, tileSet.tileShape) {
        selectedShape = tileSet.tileShape
        tileWidthInput = tileSet.tileSize.width.toString()
        tileHeightInput = tileSet.tileSize.height.toString()
        if (tileSet.tileShape == TileShape.SQUARE) {
            squareSizeInput = tileSet.tileSize.width.toString() // Assuming width and height are same for square
        }
        parseError = null
    }

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Tileset: ${tileSet.name}",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // Tile Shape Dropdown
        Text("Tile Shape:", style = MaterialTheme.typography.labelLarge)
        Spacer(modifier = Modifier.height(8.dp))
        ExposedDropdownMenuBox(
            expanded = dropdownExpanded,
            onExpandedChange = { dropdownExpanded = !dropdownExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = selectedShape.name,
                onValueChange = { /* Read only, changed by dropdown */ },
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
                            parseError = null // Clear error when shape changes
                            // When changing to SQUARE, sync squareSizeInput
                            if (shape == TileShape.SQUARE) {
                                squareSizeInput = tileWidthInput // Or some other logic if preferred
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
                    // Sync internal width/height inputs for apply logic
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
        } else { // RECTANGLE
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
                            tileSetId = tileSet.name,
                            newTileWidth = newWidth,
                            newTileHeight = newHeight,
                            newShape = selectedShape // Pass the selected shape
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
        Text(
            "Source: ${tileSet.sourceImage?.let { "Image (${it.width}x${it.height})" } ?: "None"}",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            "Current Tiles: ${tileSet.tiles.size} (${tileSet.columns} cols x ${tileSet.rows} rows)",
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            "Current Tile Size: ${tileSet.tileSize.width}px x ${tileSet.tileSize.height}px (${tileSet.tileShape.name})", // Display shape
            style = MaterialTheme.typography.bodySmall
        )
    }
}
