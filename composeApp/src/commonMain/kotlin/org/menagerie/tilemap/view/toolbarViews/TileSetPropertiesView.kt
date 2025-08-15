package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
// import androidx.compose.foundation.layout.width // Not strictly needed here with weights
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.menagerie.tilemap.model.PropertyUpdateAction
import org.menagerie.tilemap.model.TileSet
// For Android logging:
// import android.util.Log

// A simple logging facade for multiplatform (optional, you can just use println)
object Logger {
    fun d(tag: String, message: String) {
        println("D/$tag: $message") // For JVM/Desktop/Web
        // android.util.Log.d(tag, message) // For Android
    }
    fun w(tag: String, message: String) {
        println("W/$tag: $message") // For JVM/Desktop/Web
        // android.util.Log.w(tag, message) // For Android
    }
}


@Composable
fun TileSetPropertiesView(
    tileSet: TileSet,
    onPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    modifier: Modifier = Modifier
) {
    // Remember the input field values based on the tileSet's current tileSize.
    // The key ensures that if the tileSet object itself changes OR its tileSize changes,
    // these states reset to reflect the new reality.
    var tileWidthInput by remember(tileSet.name, tileSet.tileSize.width) {
        mutableStateOf(tileSet.tileSize.width.toString())
    }
    var tileHeightInput by remember(tileSet.name, tileSet.tileSize.height) {
        mutableStateOf(tileSet.tileSize.height.toString())
    }
    var parseError by remember { mutableStateOf<String?>(null) }

    // This LaunchedEffect will re-initialize the input fields if the tileSet instance
    // or its specific properties (like tileSize) change from an external update
    // (e.g., after successful re-processing in TileMapEditorView).
    LaunchedEffect(tileSet.name, tileSet.tileSize) {
        Logger.d("TileSetPropertiesView", "TileSet changed or tileSize updated for ${tileSet.name}. Updating input fields.")
        tileWidthInput = tileSet.tileSize.width.toString()
        tileHeightInput = tileSet.tileSize.height.toString()
        parseError = null // Clear any previous error when the tileset context changes
    }

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Tileset: ${tileSet.name}",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Text("Define Tile Dimensions (pixels):", style = MaterialTheme.typography.labelLarge)
        Spacer(modifier = Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = tileWidthInput,
                onValueChange = {
                    tileWidthInput = it.filter { char -> char.isDigit() }
                    parseError = null // Clear error on input change
                },
                label = { Text("Width") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                isError = parseError != null, // Show error state on this field too
                modifier = Modifier.weight(1f).padding(end = 4.dp)
            )
            Text("x", modifier = Modifier.padding(horizontal = 4.dp))
            OutlinedTextField(
                value = tileHeightInput,
                onValueChange = {
                    tileHeightInput = it.filter { char -> char.isDigit() }
                    parseError = null // Clear error on input change
                },
                label = { Text("Height") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                isError = parseError != null, // Show error state on this field too
                modifier = Modifier.weight(1f).padding(start = 4.dp)
            )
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
                val newWidth = tileWidthInput.toIntOrNull()
                val newHeight = tileHeightInput.toIntOrNull()

                if (newWidth != null && newWidth > 0 && newHeight != null && newHeight > 0) {
                    parseError = null
                    Logger.d("TileSetPropertiesView", "Attempting to update dimensions for ${tileSet.name} to ${newWidth}x${newHeight}")
                    onPropertyChanged(
                        PropertyUpdateAction.UpdateTileSetDimensions(
                            tileSetId = tileSet.name, // Ensure tileSet.name is a unique identifier
                            newTileWidth = newWidth,
                            newTileHeight = newHeight
                        )
                    )
                } else {
                    parseError = "Width and Height must be positive numbers."
                    Logger.w("TileSetPropertiesView", "Invalid dimensions input: W='$tileWidthInput', H='$tileHeightInput'")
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
            "Current Tile Size: ${tileSet.tileSize.width}px x ${tileSet.tileSize.height}px",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

