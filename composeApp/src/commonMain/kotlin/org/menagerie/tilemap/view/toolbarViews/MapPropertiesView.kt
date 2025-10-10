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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.menagerie.tilemap.model.DEFAULT_TILE_PIXEL_HEIGHT
import org.menagerie.tilemap.model.DEFAULT_TILE_PIXEL_WIDTH
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileMap


@Composable
fun MapPropertiesView(
    tileMap: TileMap,
    currentDefaultNewLayerGridWidth: Int,
    currentDefaultNewLayerGridHeight: Int,
    defaultNewTileSetWidth: Int,
    defaultNewTileSetHeight: Int,
    onPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    modifier: Modifier = Modifier
) {
    //region VARS
    var defaultLayerGridWidthInput by remember(currentDefaultNewLayerGridWidth) { mutableStateOf(currentDefaultNewLayerGridWidth.toString()) }
    var defaultLayerGridHeightInput by remember(currentDefaultNewLayerGridHeight) { mutableStateOf(currentDefaultNewLayerGridHeight.toString()) }
    var defaultLayerDimValidationError by remember { mutableStateOf<String?>(null) }

    var defaultTileSetWidthInput by remember(defaultNewTileSetWidth) { mutableStateOf(defaultNewTileSetWidth.toString()) }
    var defaultTileSetHeightInput by remember(defaultNewTileSetHeight) { mutableStateOf(defaultNewTileSetHeight.toString()) }
    var defaultTileSetDimValidationError by remember { mutableStateOf<String?>(null) }

    var mapWidthInput by remember(tileMap.mapWidth) { mutableStateOf(tileMap.mapWidth.toString()) }
    var mapHeightInput by remember(tileMap.mapHeight) { mutableStateOf(tileMap.mapHeight.toString()) }
    var mapDimValidationError by remember { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current
    //endregion

    //region FocusRequesters
    val defaultLayerWidthFR = remember { FocusRequester() }
    val defaultLayerHeightFR = remember { FocusRequester() }

    val defaultTileSetWidthFR = remember { FocusRequester() }
    val defaultTileSetHeightFR = remember { FocusRequester() }

    val mapWidthFR = remember { FocusRequester() }
    val mapHeightFR = remember { FocusRequester() }
    //endregion

    //region Body
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        //region Defaults
        var isDefaultDimSectionExpanded by remember { mutableStateOf(true) }

        Row(
            modifier = Modifier.fillMaxWidth().clickable { isDefaultDimSectionExpanded = !isDefaultDimSectionExpanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Map Defaults",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { isDefaultDimSectionExpanded = !isDefaultDimSectionExpanded }) {
                Icon(
                    imageVector = if (isDefaultDimSectionExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isDefaultDimSectionExpanded) "Collapse Default Dimensions" else "Expand Default Dimensions",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(top = 2.dp, bottom = 16.dp),
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline
        )

        AnimatedVisibility(isDefaultDimSectionExpanded) {
            Column {
                //region Layer Size
                val submitDefaultLayerGridDimensions = {
                    val newGridWidth = defaultLayerGridWidthInput.toIntOrNull()
                    val newGridHeight = defaultLayerGridHeightInput.toIntOrNull()
                    if (newGridWidth != null && newGridWidth > 0 && newGridHeight != null && newGridHeight > 0) {
                        defaultLayerDimValidationError = null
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
                    focusManager.clearFocus()
                }

                Text(
                    "Default New Layer Grid Size (Tiles):",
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
                    label = { Text("Default Layer Width (Tiles)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitDefaultLayerGridDimensions() }),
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
                        .onFocusChanged {
                            if (!it.isFocused) {
                                submitDefaultLayerGridDimensions()
                            }
                        }
                )
                OutlinedTextField(
                    value = defaultLayerGridHeightInput,
                    onValueChange = {
                        defaultLayerGridHeightInput = it.filter { char -> char.isDigit() }
                        defaultLayerDimValidationError = null
                    },
                    label = { Text("Default Layer Height (Tiles)") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submitDefaultLayerGridDimensions() }
                    ),
                    singleLine = true,
                    isError = defaultLayerDimValidationError != null && "height" in defaultLayerDimValidationError!!.lowercase(),
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                        .focusRequester(defaultLayerHeightFR)
                        .focusProperties {
                            next = defaultTileSetWidthFR
                            previous = defaultLayerWidthFR
                        }
                        .onPreviewKeyEvent { keyEvent ->
                            handleTabNavigation(
                                keyEvent,
                                defaultLayerWidthFR,
                                defaultTileSetWidthFR
                            )
                        }
                        .onFocusChanged {
                            if (!it.isFocused) {
                                submitDefaultLayerGridDimensions()
                            }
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
                //endregion

                Spacer(Modifier.size(16.dp))

                //region Tileset Tile Size
                val submitDefaultTileSetDimensions = {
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
                    focusManager.clearFocus()
                }

                Text(
                    "Default New Tileset Tile Size (Pixels):",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp, top = 8.dp)
                )
                OutlinedTextField(
                    value = defaultTileSetWidthInput,
                    onValueChange = {
                        defaultTileSetWidthInput = it.filter { char -> char.isDigit() }
                        defaultTileSetDimValidationError = null
                    },
                    label = { Text("Default Tile Width (px)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitDefaultTileSetDimensions() }),
                    isError = defaultTileSetDimValidationError != null && "width" in defaultTileSetDimValidationError!!.lowercase(),
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                        .focusRequester(defaultTileSetWidthFR)
                        .focusProperties {
                            next = defaultTileSetHeightFR
                            previous = defaultLayerHeightFR
                        }
                        .onPreviewKeyEvent { keyEvent ->
                            handleTabNavigation(
                                keyEvent,
                                defaultLayerHeightFR,
                                defaultTileSetHeightFR
                            )
                        }
                        .onFocusChanged {
                            if (!it.isFocused) {
                                submitDefaultTileSetDimensions()
                            }
                        }
                )
                OutlinedTextField(
                    value = defaultTileSetHeightInput, // Renamed from defaultTileHeightInput
                    onValueChange = {
                        defaultTileSetHeightInput = it.filter { char -> char.isDigit() }
                        defaultTileSetDimValidationError = null
                    },
                    label = { Text("Default Tile Height (px)") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitDefaultTileSetDimensions() }),
                    singleLine = true,
                    isError = defaultTileSetDimValidationError != null && "height" in defaultTileSetDimValidationError!!.lowercase(),
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                        .focusRequester(defaultTileSetHeightFR)
                        .focusProperties {
                            next = mapWidthFR
                            previous = defaultTileSetWidthFR
                        }
                        .onPreviewKeyEvent { keyEvent ->
                            handleTabNavigation(keyEvent, defaultTileSetWidthFR, mapWidthFR)
                        }
                        .onFocusChanged {
                            if (!it.isFocused) {
                                submitDefaultTileSetDimensions()
                            }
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
                    contentDescription = if (isOptimizationExpanded) "Collapse Default Dimensions" else "Expand Default Dimensions",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(bottom = 16.dp),
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline
        )
        AnimatedVisibility(isOptimizationExpanded) {
            Button(
                onClick = { onPropertyChanged(PropertyUpdateAction.OptimizeMap) },
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            ) {
                Text("Optimize Map")
            }
        }
        //endregion


        //region Map Canvas Dimensions
        val submitMapDimensions = {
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
            focusManager.clearFocus()
        }

        var isPropertiesExpanded by remember { mutableStateOf(true) }

        Row(
            modifier = Modifier.fillMaxWidth().clickable { isPropertiesExpanded = !isPropertiesExpanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Properties",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { isPropertiesExpanded = !isPropertiesExpanded }) {
                Icon(
                    imageVector = if (isPropertiesExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isPropertiesExpanded) "Collapse Default Dimensions" else "Expand Default Dimensions",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(bottom = 16.dp),
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline
        )
        AnimatedVisibility(isPropertiesExpanded) {
            Column {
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
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitMapDimensions() }),
                    isError = mapDimValidationError != null && "width" in mapDimValidationError!!.lowercase(),
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                        .focusRequester(mapWidthFR)
                        .focusProperties {
                            next = mapHeightFR
                            previous = defaultTileSetHeightFR
                        }
                        .onPreviewKeyEvent { keyEvent ->
                            handleTabNavigation(keyEvent, defaultTileSetHeightFR, mapHeightFR)
                        }
                        .onFocusChanged {
                            if (!it.isFocused) {
                                submitMapDimensions()
                            }
                        }
                )

                OutlinedTextField(
                    value = mapHeightInput,
                    onValueChange = {
                        mapHeightInput = it.filter { char -> char.isDigit() }
                        mapDimValidationError = null
                    },
                    label = { Text("Canvas Height (px)") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitMapDimensions() }),
                    singleLine = true,
                    isError = mapDimValidationError != null && "height" in mapDimValidationError!!.lowercase(),
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                        .focusRequester(mapHeightFR)
                        .focusProperties {
                            previous = mapWidthFR
                        }
                        .onPreviewKeyEvent { keyEvent ->
                            handleTabNavigation(keyEvent, mapWidthFR, null) // Next target TBD
                        }
                        .onFocusChanged {
                            if (!it.isFocused) {
                                submitMapDimensions()
                            }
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
            }
        }
        //endregion

        //region Metadata
        var isMetadataExpanded by remember { mutableStateOf(true) }

        Row(
            modifier = Modifier.fillMaxWidth().clickable { isMetadataExpanded = !isMetadataExpanded },
            verticalAlignment = Alignment.CenterVertically,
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
                    contentDescription = if (isMetadataExpanded) "Collapse Default Dimensions" else "Expand Default Dimensions",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(bottom = 16.dp),
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline
        )

        AnimatedVisibility(
            isMetadataExpanded,
        ) {
            Column {
                Text(
                    "Map Canvas: ${tileMap.mapWidth}px x ${tileMap.mapHeight}px",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    "Default New Layer Grid: $currentDefaultNewLayerGridWidth tiles x $currentDefaultNewLayerGridHeight tiles",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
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
                    "Default New Tileset Tile Size: ${defaultNewTileSetWidth}px x ${defaultNewTileSetHeight}px",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        //endregion
    }
    //endregion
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


/*
*
* PREVIEW ZONE
*
 */


@Preview
@Composable
fun MapPropertiesViewPreview() {
    var tileMap by remember {
        mutableStateOf(
            TileMap.createEmpty(
                id = 0,
                mapName = "Preview Map",
                initialDefaultNewLayerGridWidth = 32,
                initialDefaultNewLayerGridHeight = 24
            )
        )
    }
    var defaultNewTileSetWidth by remember { mutableStateOf(DEFAULT_TILE_PIXEL_WIDTH) }
    var defaultNewTileSetHeight by remember { mutableStateOf(DEFAULT_TILE_PIXEL_HEIGHT) }

    MaterialTheme {
        Surface(modifier = Modifier.width(350.dp).height(2800.dp)) {
            MapPropertiesView(
                tileMap = tileMap,
                currentDefaultNewLayerGridWidth = tileMap.defaultNewLayerGridWidth,
                currentDefaultNewLayerGridHeight = tileMap.defaultNewLayerGridHeight,
                defaultNewTileSetWidth = defaultNewTileSetWidth,
                defaultNewTileSetHeight = defaultNewTileSetHeight,
                onPropertyChanged = { action ->
                    when (action) {
                        is PropertyUpdateAction.UpdateDefaultNewLayerGridDimensions -> {
                            tileMap = tileMap.copy(
                                defaultNewLayerGridWidth = action.newDefaultGridWidth,
                                defaultNewLayerGridHeight = action.newDefaultGridHeight
                            )
                        }

                        is PropertyUpdateAction.UpdateDefaultNewTileSetDimensions -> {
                            defaultNewTileSetWidth = action.newDefaultWidth
                            defaultNewTileSetHeight = action.newDefaultHeight
                        }

                        is PropertyUpdateAction.ResizeMap -> {
                            tileMap = tileMap.copy(
                                mapWidth = action.width,
                                mapHeight = action.height
                            )
                        }

                        is PropertyUpdateAction.OptimizeMap -> {
                            println("Optimize Map clicked in preview.")
                        }

                        else -> {
                            println("Action not handled in preview: $action")
                        }
                    }
                }
            )
        }
    }
}
