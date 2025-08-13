package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.EditorSelection
import org.menagerie.tilemap.model.PropertyUpdateAction

@Composable
fun PropertiesToolbar(
    currentSelection: EditorSelection?,
    onSelectionPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    modifier: Modifier = Modifier,
    ) {
    Column(
        modifier = modifier
        .fillMaxHeight()
        .width(220.dp)
        .background(color = MaterialTheme.colorScheme.surfaceVariant)
        .padding(all = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {

        if (currentSelection == null) {
            Text("No item selected", style = MaterialTheme.typography.titleMedium)
        }
        else {
            when (currentSelection) {
                is EditorSelection.MapSelected -> {
                    MapPropertiesView(
                        tileMap = currentSelection.tileMap,
                        onPropertyChanged = onSelectionPropertyChanged // Pass the generic callback
                    )
                }

                is EditorSelection.LayerSelected -> {

                }
                is EditorSelection.TileInstanceSelected -> {

                }
                is EditorSelection.TileSetSelected -> {

                }
            }
        }
    }
}