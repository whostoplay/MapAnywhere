package org.menagerie.tilemap.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.EditorSelection
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileMap
import org.menagerie.tilemap.view.toolbarViews.EditorTool
import org.menagerie.tilemap.view.toolbarViews.PropertiesToolbar

const val DEFAULT_TILE_PIXEL_SIZE = 32

@Composable
fun TileMapEditorView() {

    var currentTool by remember { mutableStateOf(EditorTool.PENCIL) }
    val currentBrushId by remember {mutableStateOf(1)}

    var tileMap by remember {mutableStateOf<TileMap?>(null)}
    var mapInitialised by remember {mutableStateOf(false)}

    var currentEditorSelection by remember {mutableStateOf<EditorSelection?>(null)}

    LaunchedEffect(tileMap) {
        tileMap?.let {
            currentEditorSelection = EditorSelection.MapSelected(it)
        }
    }

    val onCanvasReadyInit: (canvasSize : IntSize) -> Unit = { canvasActualSize ->
        if(!mapInitialised) {
            val canvasWidthPx = canvasActualSize.width
            val canvasHeightPx = canvasActualSize.height

            if(canvasHeightPx > 0 && canvasWidthPx > 0) {
                val numTilesX = canvasWidthPx / DEFAULT_TILE_PIXEL_SIZE
                val numTilesY = canvasHeightPx / DEFAULT_TILE_PIXEL_SIZE

                if(numTilesY > 0 && numTilesX > 0) {
                    tileMap = TileMap.createEmpty(
                        width = numTilesX,
                        height = numTilesY,
                        tilePixelSize = DEFAULT_TILE_PIXEL_SIZE
                    )
                    mapInitialised = true
                }
            }
        }
    }

    //PROPERTY UPDATES
    val handlePropertyUpdate: (action: PropertyUpdateAction) -> Unit = { receivedAction ->
        when(receivedAction) {
            is PropertyUpdateAction.UpdateMapSize -> {
                val currentMapInstance = tileMap
                if (currentMapInstance == null) {
                    // If there's no map yet, just create an empty one
                    tileMap = TileMap.createEmpty(
                        width = receivedAction.newWidth,
                        height = receivedAction.newHeight,
                        tilePixelSize = DEFAULT_TILE_PIXEL_SIZE
                    )
                } else {
                    // There is an existing map, so resize it
                    val newResizedMap = TileMap.createResized( // This now uses your updated method
                        originalMap = currentMapInstance,
                        newWidth = receivedAction.newWidth,
                        newHeight = receivedAction.newHeight
                    )
                    tileMap = newResizedMap
                }
                mapInitialised = true
            }
        }
    }


    Row(modifier = Modifier.fillMaxSize()) {
        EditorToolbar(
            currentTool = currentTool,
            onToolSelected = { tool
                ->
                currentTool = tool
            }
        )

        //Canvas and Palette
        Column(Modifier.fillMaxSize().weight(1f)) {
            //Box for Canvas
                MapCanvas(
                    tileMap = tileMap,
                    modifier = Modifier
                        .weight(0.7f)
                        .fillMaxWidth()
                        .padding(all = 8.dp)
                        .background(MaterialTheme.colorScheme.surfaceDim),
                    onTilePaint = onTilePaint@{ x, y ->
                        tileMap?.let { currentMap ->
                            if (currentTool == EditorTool.PENCIL) {
                                if (tileMap?.layers?.firstOrNull()
                                        ?.getTileId(x, y) != currentBrushId
                                ) {
                                    tileMap = tileMap?.withTileAt(
                                        layerIndex = 0,
                                        x = x,
                                        y = y,
                                        newTileId = currentBrushId
                                    )
                                }
                            }
                        }
                    },
                    onCanvasReady = onCanvasReadyInit,
                )

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .weight(0.3f)
                    .fillMaxWidth()
                    .background(Color.DarkGray)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            )
            {
                Text("Tile Palette Area", color = Color.White)
            }
        }
        PropertiesToolbar(
            currentSelection = currentEditorSelection,
            onSelectionPropertyChanged = handlePropertyUpdate
        )
    }



}

@Composable
fun EditorToolbar(
    currentTool: EditorTool,
    onToolSelected: (EditorTool) -> Unit) {

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(color = Color.DarkGray)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Tools",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))

        IconButton(onClick = { onToolSelected(EditorTool.PENCIL) }) {
            Icon(
                imageVector = Icons.Filled.Create,
                contentDescription = "Pencil Tool",
                tint = if (currentTool == EditorTool.PENCIL) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

