package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.EditorSelection
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileMap

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertiesToolbar(
    tileMapInstance: TileMap?,
    currentSelection: EditorSelection?,
    onSelectionChange: (newSelection: EditorSelection) -> Unit,
    onSelectionPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = mutableListOf<String>()
    if (tileMapInstance != null) {
        tabs.add("Map")
    }
    tileMapInstance?.tileSets?.forEach { ts ->
        tabs.add(ts.name)
    }

    var selectedTabIndex by remember { mutableStateOf(0) }

    LaunchedEffect(currentSelection, tabs.size) {
        val newIndex = when (currentSelection) {
            is EditorSelection.MapSelected -> 0
            is EditorSelection.TileSetSelected -> {
                val tileSetName = currentSelection.tileset.name
                tabs.indexOf(tileSetName).coerceAtLeast(0)
            }
            null -> if (tabs.isNotEmpty()) 0 else -1
            else -> selectedTabIndex
        }
        if (newIndex != -1 && newIndex < tabs.size) {
            selectedTabIndex = newIndex
        } else if (tabs.isNotEmpty()) {
            selectedTabIndex = 0
        }
    }


    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(250.dp)
            .background(color = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (tabs.isNotEmpty()) {
            TabRow(selectedTabIndex = selectedTabIndex) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = {
                            selectedTabIndex = index

                            if (title == "Map" && tileMapInstance != null) {
                                onSelectionChange(EditorSelection.MapSelected(tileMapInstance))
                            } else {
                                tileMapInstance?.tileSets?.find { it.name == title }?.let {
                                    onSelectionChange(EditorSelection.TileSetSelected(it))
                                }
                            }
                        },
                        text = { Text(title, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                Text("No map loaded", style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(modifier = Modifier.padding(all = 12.dp).fillMaxSize()) {
            when (currentSelection) {
                is EditorSelection.MapSelected -> {
                    MapPropertiesView(
                        tileMap = currentSelection.tileMap,
                        onPropertyChanged = onSelectionPropertyChanged
                    )
                }
                is EditorSelection.TileSetSelected -> {
                    TileSetPropertiesView(
                        tileSet = currentSelection.tileset,
                        onPropertyChanged = onSelectionPropertyChanged
                    )
                }
                null -> {

                }
                is EditorSelection.LayerSelected -> { Text("Layer Properties (WIP)")}
                is EditorSelection.TileInstanceSelected -> { Text("Tile Instance Properties (WIP)")}
            }
        }
    }
}

