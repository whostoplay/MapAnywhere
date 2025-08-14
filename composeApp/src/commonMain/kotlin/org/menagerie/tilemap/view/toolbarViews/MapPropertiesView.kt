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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
    val heightFR = remember { FocusRequester() }
    val setNewSizeFR = remember { FocusRequester() }

    Text(
        text = "Map Properties",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(16.dp))

    Text("Map Dimensions (Tiles):", style = MaterialTheme.typography.labelMedium)
    OutlinedTextField(
        value = inputWidth,
        onValueChange = { inputWidth = it.filter { char -> char.isDigit() } },
        label = { Text("Width") },
        modifier = Modifier
            .padding(vertical = 4.dp)
            .fillMaxWidth()
            .focusRequester(widthFocusRequester)
            .focusProperties {
                previous = setNewSizeFR
                next = heightFR
            }
            .onPreviewKeyEvent { event -> //Take over Tab in the text fields to move through the properties list instead
                handleTabNavigation(
                    event = event,
                    previousRequester = setNewSizeFR,
                    nextRequester = heightFR
                )
            },
    )
    OutlinedTextField(
        value = inputHeight,
        onValueChange = {inputHeight = it.filter { char -> char.isDigit() } },
        label = {Text("Height")},
        modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth()
            .focusRequester(heightFR)
            .focusProperties{
                previous = widthFocusRequester
                next = setNewSizeFR
            }
            .onPreviewKeyEvent { event ->
                handleTabNavigation(
                    event,
                    widthFocusRequester,
                    setNewSizeFR,
                )
            },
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
            .focusRequester(setNewSizeFR)
            .focusProperties{
                previous = heightFR
                next = widthFocusRequester
            }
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

fun handleTabNavigation(
    event: KeyEvent,
    previousRequester: FocusRequester?,
    nextRequester: FocusRequester?
): Boolean {
    if (event.key == Key.Tab && event.type == KeyEventType.KeyDown) {
        if (event.isShiftPressed) {
            previousRequester?.requestFocus()
        } else {
            nextRequester?.requestFocus()
        }
        return true // Event was handled
    }
    return false // Event was not Tab navigation, let others handle it
}
