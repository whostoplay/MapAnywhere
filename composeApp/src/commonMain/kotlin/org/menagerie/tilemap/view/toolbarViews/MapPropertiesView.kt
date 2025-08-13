package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileMap

@Composable
fun MapPropertiesView(
    tileMap: TileMap,
    onPropertyChanged: (action: PropertyUpdateAction) -> Unit
) {
    var inputWidth by remember (tileMap) { mutableStateOf(tileMap.mapWidth.toString()) }
    var inputHeight by remember (tileMap) {mutableStateOf(tileMap.mapHeight.toString())}

    // Create a FocusRequester for the Width TextField
    val widthFocusRequester = remember { FocusRequester() }

    Text(
        text = "Map Properties",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(16.dp))

    Text("Map Dimensions (Tiles):", style = MaterialTheme.typography.labelMedium)
    OutlinedTextField(
        value = inputWidth,
        onValueChange = {inputWidth = it.filter { char -> char.isDigit() } },
        label = {Text("Width")},
        modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth(),
        )
    OutlinedTextField(
        value = inputHeight,
        onValueChange = {inputHeight = it.filter { char -> char.isDigit() } },
        label = {Text("Height")},
        modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth(),
    )

    Button(
        onClick = {
            val newWidth = inputWidth.toIntOrNull()
            val newHeight = inputHeight.toIntOrNull()
            if(newWidth != null && newHeight != null && newHeight > 0 && newWidth > 0)
            {
                onPropertyChanged(PropertyUpdateAction.UpdateMapSize(newWidth, newHeight))
            }
        },
        modifier = Modifier.padding(top = 8.dp).fillMaxWidth()
    ) {
        Text("Resize Map")
    }

    Spacer(modifier = Modifier.height(16.dp))


    LaunchedEffect(Unit) {
        println("Attempting to request focus for width TextField...")
        try {
            widthFocusRequester.requestFocus()
            println("Successfully called requestFocus for width TextField.")
        } catch (e: Exception) {
            println("Error during requestFocus: ${e.message}")
        }
    }


}