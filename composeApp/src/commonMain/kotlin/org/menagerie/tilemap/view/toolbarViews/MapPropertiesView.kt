package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
    onPropertyChanged: (action: PropertyUpdateAction) -> Unit,
    modifier: Modifier = Modifier
) {

    var inputWidth by remember(tileMap.mapWidth) { mutableStateOf(tileMap.mapWidth.toString()) }
    var inputHeight by remember(tileMap.mapHeight) { mutableStateOf(tileMap.mapHeight.toString()) }

    // FocusRequesters
    val widthFocusRequester = remember { FocusRequester() }
    val heightFR = remember { FocusRequester() }
    val setNewSizeFR = remember { FocusRequester() }

    var validationError by remember { mutableStateOf<String?>(null) }



    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Map Properties",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Text(
            "Map Dimensions (Tiles):",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )

        OutlinedTextField(
            value = inputWidth,
            onValueChange = {
                inputWidth = it.filter { char -> char.isDigit() }
                validationError = null
            },
            label = { Text("Width") },
            singleLine = true,
            isError = validationError != null && "width" in validationError!!.lowercase(),
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .focusRequester(widthFocusRequester)
                .focusProperties {
                    previous = setNewSizeFR
                    next = heightFR
                }
                .onPreviewKeyEvent { event ->
                    handleTabNavigation(
                        event = event,
                        previousRequester = setNewSizeFR,
                        nextRequester = heightFR
                    )
                },
        )

        OutlinedTextField(
            value = inputHeight,
            onValueChange = {
                inputHeight = it.filter { char -> char.isDigit() }
                validationError = null
            },
            label = { Text("Height") },
            singleLine = true,
            isError = validationError != null && "height" in validationError!!.lowercase(),
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .focusRequester(heightFR)
                .focusProperties {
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

        validationError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth()
            )
        }

        Button(
            onClick = {
                val newWidth = inputWidth.toIntOrNull()
                val newHeight = inputHeight.toIntOrNull()
                if (newWidth != null && newWidth > 0 && newHeight != null && newHeight > 0) {
                    validationError = null
                    onPropertyChanged(PropertyUpdateAction.UpdateMapSize(newWidth, newHeight))
                } else {
                    var errorMsg = ""
                    if (newWidth == null || newWidth <= 0) errorMsg += "Invalid width. "
                    if (newHeight == null || newHeight <= 0) errorMsg += "Invalid height."
                    validationError = errorMsg.trim()
                }
            },
            modifier = Modifier
                .padding(top = 8.dp, bottom = 8.dp)
                .fillMaxWidth()
                .focusRequester(setNewSizeFR)
                .focusProperties {
                    previous = heightFR
                    next = widthFocusRequester
                }
        ) {
            Text("Resize Map")
        }
    }


    LaunchedEffect(key1 = tileMap, key2 = Unit) {
        println("MapPropertiesView: Attempting to request focus for width TextField...")
        try {
            widthFocusRequester.requestFocus()
            println("MapPropertiesView: Successfully called requestFocus for width TextField.")
        } catch (e: Exception) {
            println("MapPropertiesView: Error during requestFocus: ${e.message}")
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
        return true
    }
    return false
}
