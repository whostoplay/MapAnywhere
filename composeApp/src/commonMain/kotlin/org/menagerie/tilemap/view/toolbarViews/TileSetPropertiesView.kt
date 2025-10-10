package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions // Import for KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager // Import for clearing focus
import androidx.compose.ui.text.input.ImeAction // Import for ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.ui.tooling.preview.Preview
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
    //region Vars
    var selectedShape by remember(tileSet.id, tileSet.tileShape) {
        mutableStateOf(tileSet.tileShape)
    }
    var squareSizeInput by remember(tileSet.id, tileSet.tileSize.first) {
        mutableStateOf(tileSet.tileSize.first.toString())
    }
    var tileWidthInput by remember(tileSet.id, tileSet.tileSize.first) {
        mutableStateOf(tileSet.tileSize.first.toString())
    }
    var tileHeightInput by remember(tileSet.id, tileSet.tileSize.second) {
        mutableStateOf(tileSet.tileSize.second.toString())
    }
    var parseError by remember { mutableStateOf<String?>(null) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    var currentNameTfv by remember(tileSet.id, tileSet.name) {
        mutableStateOf(TextFieldValue(tileSet.name))
    }

    val focusManager = LocalFocusManager.current

    //region Submission Handlers
    val submitNameChange = {
        val newName = currentNameTfv.text.trim()
        if (newName.isNotBlank() && newName != tileSet.name) {
            onPropertyChanged(
                PropertyUpdateAction.UpdateTileSetName(
                    tileSetId = tileSet.id,
                    newName = newName
                )
            )
            focusManager.clearFocus()
        } else if (newName.isBlank()) {
            currentNameTfv = TextFieldValue(tileSet.name)
            focusManager.clearFocus()
        } else {
            focusManager.clearFocus()
        }
    }

    val submitDimensionsChange = submitDimensionsChange@{
        val finalWidthInput =
            if (selectedShape == TileShape.SQUARE) squareSizeInput else tileWidthInput
        val finalHeightInput =
            if (selectedShape == TileShape.SQUARE) squareSizeInput else tileHeightInput

        val newWidth = finalWidthInput.toIntOrNull()
        val newHeight = finalHeightInput.toIntOrNull()

        if (newWidth != null && newWidth > 0 && newHeight != null && newHeight > 0) {
            tileSet.sourceImage?.let {
                if (it.width % newWidth != 0 || it.height % newHeight != 0) {
                    parseError = "Tile dimensions must evenly divide the source image dimensions (${it.width}x${it.height})."
                    return@submitDimensionsChange
                }
            }
            parseError = null
            onPropertyChanged(
                PropertyUpdateAction.UpdateTileSetDimensions(
                    tileSetId = tileSet.id,
                    newTileWidth = newWidth,
                    newTileHeight = newHeight,
                    newShape = selectedShape
                )
            )
            focusManager.clearFocus()
        } else {
            parseError = "Dimensions must be positive numbers."
        }
    }
    //endregion
    //endregion

    LaunchedEffect(tileSet.id, tileSet.name, tileSet.tileSize, tileSet.tileShape) {
        currentNameTfv = TextFieldValue(tileSet.name)
        selectedShape = tileSet.tileShape
        tileWidthInput = tileSet.tileSize.first.toString()
        tileHeightInput = tileSet.tileSize.second.toString()
        squareSizeInput = tileSet.tileSize.first.toString() // Always update from tileSet's width
        parseError = null
    }

    //region Body
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        //region Properties
        var isPropertiesExpanded by remember { mutableStateOf(true) }
        Row(
            modifier = Modifier.fillMaxWidth().clickable { isPropertiesExpanded = !isPropertiesExpanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Properties",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { isPropertiesExpanded = !isPropertiesExpanded }) {
                Icon(
                    imageVector = if (isPropertiesExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isPropertiesExpanded) "Collapse Properties" else "Expand Properties",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(top = 2.dp, bottom = 16.dp),
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline
        )

        AnimatedVisibility(isPropertiesExpanded) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                //region Name
                OutlinedTextField(
                    value = currentNameTfv,
                    onValueChange = { textFieldValue ->
                        currentNameTfv = textFieldValue
                    },
                    label = { Text("Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions.Default.copy(
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submitNameChange() }
                    ),
                    modifier = Modifier.fillMaxWidth().onFocusChanged {
                        if (!it.isFocused) {
                            submitNameChange()
                        }
                    }
                )
                //endregion

                Spacer(modifier = Modifier.height(16.dp))

                //region Tile Shape
                Text(
                    "Tile Shape:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Start)
                )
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
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        TileShape.entries.forEach { shape ->
                            DropdownMenuItem(
                                text = { Text(shape.name) },
                                onClick = {
                                    selectedShape = shape
                                    dropdownExpanded = false
                                    parseError = null
                                    if (shape == TileShape.SQUARE) {
                                        val currentW = tileWidthInput.toIntOrNull()
                                        squareSizeInput = if (currentW != null && currentW > 0) {
                                            tileWidthInput
                                        } else {
                                            tileSet.tileSize.first.toString()
                                        }
                                        tileHeightInput = squareSizeInput
                                    }
                                }
                            )
                        }
                    }
                }
                //endregion

                Spacer(modifier = Modifier.height(16.dp))

                //region Tile Dimensions
                Text(
                    "Define Tile Dimensions (pixels):",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (selectedShape == TileShape.SQUARE) {
                    OutlinedTextField(
                        value = squareSizeInput,
                        onValueChange = {
                            val filteredInput = it.filter { char -> char.isDigit() }
                            squareSizeInput = filteredInput
                            tileWidthInput = filteredInput
                            tileHeightInput = filteredInput
                            parseError = null
                        },
                        label = { Text("Size") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { submitDimensionsChange() }
                        ),
                        singleLine = true,
                        isError = parseError != null,
                        modifier = Modifier.fillMaxWidth().onFocusChanged {
                            if (!it.isFocused) {
                                submitDimensionsChange()
                            }
                        }
                    )
                } else { // RECTANGLE or other non-square shapes
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = tileWidthInput,
                            onValueChange = {
                                tileWidthInput = it.filter { char -> char.isDigit() }
                                parseError = null
                            },
                            label = { Text("Width") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { submitDimensionsChange() }
                            ),
                            singleLine = true,
                            isError = parseError != null,
                            modifier = Modifier.weight(1f).padding(end = 4.dp).onFocusChanged {
                                if (!it.isFocused) {
                                    submitDimensionsChange()
                                }
                            }
                        )
                        Text("x", modifier = Modifier.padding(horizontal = 4.dp))
                        OutlinedTextField(
                            value = tileHeightInput,
                            onValueChange = {
                                tileHeightInput = it.filter { char -> char.isDigit() }
                                parseError = null
                            },
                            label = { Text("Height") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { submitDimensionsChange() }
                            ),
                            singleLine = true,
                            isError = parseError != null,
                            modifier = Modifier.weight(1f).padding(start = 4.dp).onFocusChanged {
                                if (!it.isFocused) {
                                    submitDimensionsChange()
                                }
                            }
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
                //endregion

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
        //endregion

        //region Metadata
        var isMetadataExpanded by remember { mutableStateOf(true) }
        Row(
            modifier = Modifier.fillMaxWidth().clickable { isMetadataExpanded = !isMetadataExpanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Metadata",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { isMetadataExpanded = !isMetadataExpanded }) {
                Icon(
                    imageVector = if (isMetadataExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isMetadataExpanded) "Collapse Metadata" else "Expand Metadata",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(top = 2.dp, bottom = 16.dp),
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline
        )
        AnimatedVisibility(isMetadataExpanded) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    "Source: ${tileSet.sourceImage?.let { "Image (${tileSet.sourceName})" } ?: "None"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Source Size: ${tileSet.sourceImage?.let { "Image (${it.width}x${it.height})" } ?: "None"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Current Tiles: ${tileSet.tiles.size} (${tileSet.columns} cols x ${tileSet.rows} rows)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Current Tile Size & Shape: ${tileSet.tileSize.first}px x ${tileSet.tileSize.second}px (${tileSet.tileShape.name})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        //endregion
    }
    //endregion
}


/*
*
* PREVIEW ZONE
*
 */


@Preview
@Composable
fun TileSetPropertiesViewPreview() {
    MaterialTheme {
        Surface {
            Box(modifier = Modifier.width(300.dp).height(600.dp)) {
                // A sample TileSet without a source image for preview purposes.
                val sampleTileSet = TileSet(
                    id = 1,
                    name = "Sample TileSet",
                    sourceImage = null, // Using null to avoid resource loading issues in preview
                    tileSize = 32 to 32,
                    tileShape = TileShape.SQUARE,
                    tiles = emptyMap(),
                    columns = 0,
                    rows = 0
                )

                TileSetPropertiesView(
                    tileSet = sampleTileSet,
                    onPropertyChanged = { action ->
                        // This is a dummy action for preview, you can log it if needed.
                        println("Preview Action: $action")
                    }
                )
            }
        }
    }
}
