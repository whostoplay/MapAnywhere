package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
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
    //region Vars
    val focusManager = LocalFocusManager.current

    var layerNameInput by remember(layer.id, layer.name) { mutableStateOf(layer.name) }
    var layerIsVisible by remember(layer.id, layer.isVisible) { mutableStateOf(layer.isVisible) }

    val currentTilePixelWidth = layer.tilePixelWidth
    val currentTilePixelHeight = layer.tilePixelHeight
    val currentTileShape = layer.tileShape

    var selectedTileShape by remember(layer.id, currentTileShape) { mutableStateOf(currentTileShape) }
    var tilePixelSquareSizeInput by remember(layer.id, currentTilePixelWidth) { mutableStateOf(currentTilePixelWidth.toString()) }
    var tilePixelWidthInput by remember(layer.id, currentTilePixelWidth) { mutableStateOf(currentTilePixelWidth.toString()) }
    var tilePixelHeightInput by remember(layer.id, currentTilePixelHeight) { mutableStateOf(currentTilePixelHeight.toString()) }
    var tilePixelSizeValidationError by remember { mutableStateOf<String?>(null) }
    var tileShapeDropdownExpanded by remember { mutableStateOf(false) }

    val currentGridWidth = layer.layerGridWidth
    val currentGridHeight = layer.layerGridHeight
    var gridWidthInput by remember(layer.id, currentGridWidth) { mutableStateOf(currentGridWidth.toString()) }
    var gridHeightInput by remember(layer.id, currentGridHeight) { mutableStateOf(currentGridHeight.toString()) }
    var gridDimensionsValidationError by remember { mutableStateOf<String?>(null) }

    val currentOffsetX = layer.offsetX
    val currentOffsetY = layer.offsetY
    var offsetXInput by remember(layer.id, currentOffsetX) { mutableStateOf(currentOffsetX.toString()) }
    var offsetYInput by remember(layer.id, currentOffsetY) { mutableStateOf(currentOffsetY.toString()) }
    var offsetValidationError by remember { mutableStateOf<String?>(null) }

    val onDoneAction = KeyboardActions(onDone = { focusManager.clearFocus() })
    //endregion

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
        currentOffsetX,
        currentOffsetY
    ) {
        layerNameInput = layer.name
        layerIsVisible = layer.isVisible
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
        offsetXInput = currentOffsetX.toString()
        offsetYInput = currentOffsetY.toString()
        offsetValidationError = null
    }

    //region Body
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.Start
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
            Column {
                OutlinedTextField(
                    value = layerNameInput,
                    onValueChange = {
                        layerNameInput = it
                        onPropertyChanged(PropertyUpdateAction.UpdateLayerName(layer.id, it))
                    },
                    label = { Text("Name") },
                    singleLine = true,
                    keyboardActions = onDoneAction,
                    trailingIcon = {
                        IconButton(onClick = {
                            val newVisibility = !layerIsVisible
                            layerIsVisible = newVisibility
                            onPropertyChanged(
                                PropertyUpdateAction.UpdateLayerVisibility(
                                    layerId = layer.id,
                                    isVisible = newVisibility
                                )
                            )
                        }) {
                            Icon(
                                imageVector = if (layerIsVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (layerIsVisible) "Hide Layer" else "Show Layer"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.padding(vertical = 16.dp))

                //region Layer Grid Dimensions
                Text(
                    "Grid Dimensions (in tiles)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = gridWidthInput,
                        onValueChange = { gridWidthInput = it.filter { char -> char.isDigit() } },
                        label = { Text("Width") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            val newGridWidth = gridWidthInput.toIntOrNull()
                            val newGridHeight = gridHeightInput.toIntOrNull()
                            if (newGridWidth != null && newGridWidth > 0 && newGridHeight != null && newGridHeight > 0) {
                                val newLayerPixelWidth = newGridWidth * layer.tilePixelWidth
                                val newLayerPixelHeight = newGridHeight * layer.tilePixelHeight
                                if ((layer.offsetX + newLayerPixelWidth) > mapWidth || (layer.offsetY + newLayerPixelHeight) > mapHeight) {
                                    val requiredWidth = layer.offsetX + newLayerPixelWidth
                                    val requiredHeight = layer.offsetY + newLayerPixelHeight
                                    gridDimensionsValidationError =
                                        "Resulting layer size (${requiredWidth}x${requiredHeight}) exceeds map size (${mapWidth}x${mapHeight})."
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
                            focusManager.clearFocus()
                        }),
                        singleLine = true,
                        isError = gridDimensionsValidationError != null,
                        modifier = Modifier.weight(1f).padding(end = 4.dp)
                    )
                    Text("x", modifier = Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = gridHeightInput,
                        onValueChange = { gridHeightInput = it.filter { char -> char.isDigit() } },
                        label = { Text("Height") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            val newGridWidth = gridWidthInput.toIntOrNull()
                            val newGridHeight = gridHeightInput.toIntOrNull()
                            if (newGridWidth != null && newGridWidth > 0 && newGridHeight != null && newGridHeight > 0) {
                                val newLayerPixelWidth = newGridWidth * layer.tilePixelWidth
                                val newLayerPixelHeight = newGridHeight * layer.tilePixelHeight
                                if ((layer.offsetX + newLayerPixelWidth) > mapWidth || (layer.offsetY + newLayerPixelHeight) > mapHeight) {
                                    val requiredWidth = layer.offsetX + newLayerPixelWidth
                                    val requiredHeight = layer.offsetY + newLayerPixelHeight
                                    gridDimensionsValidationError =
                                        "Resulting layer size (${requiredWidth}x${requiredHeight}) exceeds map size (${mapWidth}x${mapHeight})."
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
                            focusManager.clearFocus()
                        }),
                        singleLine = true,
                        isError = gridDimensionsValidationError != null,
                        modifier = Modifier.weight(1f).padding(start = 4.dp)
                    )
                }
                gridDimensionsValidationError?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                //endregion

                Spacer(modifier = Modifier.padding(vertical = 16.dp))

                //region Layer Offset
                Text(
                    "Offset (in pixels)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = offsetXInput,
                        onValueChange = { offsetXInput = it.filter { c -> c.isDigit() || c == '-' } },
                        label = { Text("X") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            val newOffsetX = offsetXInput.toIntOrNull()
                            val newOffsetY = offsetYInput.toIntOrNull()
                            val layerPixelWidth = layer.layerGridWidth * layer.tilePixelWidth
                            val layerPixelHeight = layer.layerGridHeight * layer.tilePixelHeight
                            when {
                                newOffsetX == null || newOffsetY == null -> offsetValidationError = "Offsets must be valid integers."
                                newOffsetX < 0 || newOffsetY < 0 -> offsetValidationError = "Offsets cannot be negative."
                                (newOffsetX + layerPixelWidth) > mapWidth -> {
                                    val requiredWidth = newOffsetX + layerPixelWidth
                                    offsetValidationError =
                                        "Resulting layer width ($requiredWidth) exceeds map width ($mapWidth)."
                                }
                                (newOffsetY + layerPixelHeight) > mapHeight -> {
                                    val requiredHeight = newOffsetY + layerPixelHeight
                                    offsetValidationError =
                                        "Resulting layer height ($requiredHeight) exceeds map height ($mapHeight)."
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
                            focusManager.clearFocus()
                        }),
                        singleLine = true,
                        isError = offsetValidationError != null,
                        modifier = Modifier.weight(1f).padding(end = 4.dp)
                    )
                    Text("x", modifier = Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = offsetYInput,
                        onValueChange = { offsetYInput = it.filter { c -> c.isDigit() || c == '-' } },
                        label = { Text("Y") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            val newOffsetX = offsetXInput.toIntOrNull()
                            val newOffsetY = offsetYInput.toIntOrNull()
                            val layerPixelWidth = layer.layerGridWidth * layer.tilePixelWidth
                            val layerPixelHeight = layer.layerGridHeight * layer.tilePixelHeight
                            when {
                                newOffsetX == null || newOffsetY == null -> offsetValidationError = "Offsets must be valid integers."
                                newOffsetX < 0 || newOffsetY < 0 -> offsetValidationError = "Offsets cannot be negative."
                                (newOffsetX + layerPixelWidth) > mapWidth -> {
                                    val requiredWidth = newOffsetX + layerPixelWidth
                                    offsetValidationError =
                                        "Resulting layer width ($requiredWidth) exceeds map width ($mapWidth)."
                                }
                                (newOffsetY + layerPixelHeight) > mapHeight -> {
                                    val requiredHeight = newOffsetY + layerPixelHeight
                                    offsetValidationError =
                                        "Resulting layer height ($requiredHeight) exceeds map height ($mapHeight)."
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
                            focusManager.clearFocus()
                        }),
                        singleLine = true,
                        isError = offsetValidationError != null,
                        modifier = Modifier.weight(1f).padding(start = 4.dp)
                    )
                }
                offsetValidationError?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                //endregion

                Spacer(modifier = Modifier.padding(vertical = 16.dp))

                //region Tile Pixel Dimensions
                Text(
                    "Tile Dimensions (in pixels)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
                ExposedDropdownMenuBox(
                    expanded = tileShapeDropdownExpanded,
                    onExpandedChange = { tileShapeDropdownExpanded = !tileShapeDropdownExpanded },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    OutlinedTextField(
                        value = selectedTileShape.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Tile Shape") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tileShapeDropdownExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryEditable),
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
                                    if (shape == TileShape.SQUARE && tilePixelWidthInput.isNotBlank()) {
                                        tilePixelSquareSizeInput = tilePixelWidthInput
                                    }
                                }
                            )
                        }
                    }
                }

                val updateTileDimensions: () -> Unit = {
                    val finalWidthInput = if (selectedTileShape == TileShape.SQUARE) tilePixelSquareSizeInput else tilePixelWidthInput
                    val finalHeightInput = if (selectedTileShape == TileShape.SQUARE) tilePixelSquareSizeInput else tilePixelHeightInput
                    val newPixelWidth = finalWidthInput.toIntOrNull()
                    val newPixelHeight = finalHeightInput.toIntOrNull()

                    if (newPixelWidth != null && newPixelWidth > 0 && newPixelHeight != null && newPixelHeight > 0) {
                        val newLayerPixelWidth = layer.layerGridWidth * newPixelWidth
                        val newLayerPixelHeight = layer.layerGridHeight * newPixelHeight
                        if ((layer.offsetX + newLayerPixelWidth) > mapWidth || (layer.offsetY + newLayerPixelHeight) > mapHeight) {
                            val requiredWidth = layer.offsetX + newLayerPixelWidth
                            val requiredHeight = layer.offsetY + newLayerPixelHeight
                            tilePixelSizeValidationError =
                                "Resulting layer size (${requiredWidth}x${requiredHeight}) exceeds map size (${mapWidth}x${mapHeight})."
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
                    focusManager.clearFocus()
                }

                if (selectedTileShape == TileShape.SQUARE) {
                    OutlinedTextField(
                        value = tilePixelSquareSizeInput,
                        onValueChange = {
                            val filtered = it.filter(Char::isDigit)
                            tilePixelSquareSizeInput = filtered
                            tilePixelWidthInput = filtered
                            tilePixelHeightInput = filtered
                        },
                        label = { Text("Size") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { updateTileDimensions() }),
                        singleLine = true,
                        isError = tilePixelSizeValidationError != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else { // RECTANGLE
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = tilePixelWidthInput,
                            onValueChange = { tilePixelWidthInput = it.filter(Char::isDigit) },
                            label = { Text("Width") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { updateTileDimensions() }),
                            singleLine = true,
                            isError = tilePixelSizeValidationError != null,
                            modifier = Modifier.weight(1f).padding(end = 4.dp)
                        )
                        Text("x", modifier = Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = tilePixelHeightInput,
                            onValueChange = { tilePixelHeightInput = it.filter(Char::isDigit) },
                            label = { Text("Height") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { updateTileDimensions() }),
                            singleLine = true,
                            isError = tilePixelSizeValidationError != null,
                            modifier = Modifier.weight(1f).padding(start = 4.dp)
                        )
                    }
                }
                tilePixelSizeValidationError?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                //endregion
            }
        }
        //endregion

        //region Optimization
        var isOptimizationExpanded by remember { mutableStateOf(true) }
        Row(
            modifier = Modifier.fillMaxWidth().clickable { isOptimizationExpanded = !isOptimizationExpanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Optimization",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { isOptimizationExpanded = !isOptimizationExpanded }) {
                Icon(
                    imageVector = if (isOptimizationExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isOptimizationExpanded) "Collapse Optimization" else "Expand Optimization",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(top = 2.dp, bottom = 16.dp),
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline
        )
        AnimatedVisibility(isOptimizationExpanded) {
            Button(
                onClick = { onPropertyChanged(PropertyUpdateAction.OptimizeLayer) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Optimize Layer")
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
            Column {
                Text("Layer ID: ${layer.id}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Grid: ${layer.layerGridWidth}x${layer.layerGridHeight}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Tile Size: ${layer.tilePixelWidth}x${layer.tilePixelHeight}px (${layer.tileShape.name})",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        //endregion
    }
    //endregion
}
