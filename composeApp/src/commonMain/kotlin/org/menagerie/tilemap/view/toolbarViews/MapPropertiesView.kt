package org.menagerie.tilemap.view.toolbarViews

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState // Added for scrolling
import androidx.compose.foundation.verticalScroll     // Added for scrolling
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment // Added for Column alignment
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
    modifier: Modifier = Modifier // It's good practice to accept a modifier from the parent
) {
    // Use the specific properties from tileMap as keys for remember.
    // This ensures that if the tileMap instance itself is the same but these properties change,
    // the input fields will recompose and reflect the new values.
    var inputWidth by remember(tileMap.mapWidth) { mutableStateOf(tileMap.mapWidth.toString()) }
    var inputHeight by remember(tileMap.mapHeight) { mutableStateOf(tileMap.mapHeight.toString()) }

    // FocusRequesters
    val widthFocusRequester = remember { FocusRequester() }
    val heightFR = remember { FocusRequester() }
    val setNewSizeFR = remember { FocusRequester() }
    // Optional: for better error display
    var validationError by remember { mutableStateOf<String?>(null) }


    // This Column will now be scrollable if its content exceeds the available height.
    Column(
        modifier = modifier // Apply the modifier passed from the parent (e.g., PropertiesToolbar)
            .fillMaxSize()   // Make the Column fill the space given to MapPropertiesView
            .verticalScroll(rememberScrollState()) // <<--- ADDED FOR SCROLLING
            .padding(horizontal = 16.dp, vertical = 8.dp), // Add some padding around the content
        horizontalAlignment = Alignment.CenterHorizontally // Center content like the title
    ) {
        Text(
            text = "Map Properties",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp) // Added padding below title
        )

        Text(
            "Map Dimensions (Tiles):",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp) // Ensure label aligns left if column is wider
        )

        OutlinedTextField(
            value = inputWidth,
            onValueChange = {
                inputWidth = it.filter { char -> char.isDigit() }
                validationError = null // Clear error on change
            },
            label = { Text("Width") },
            singleLine = true,
            isError = validationError != null && "width" in validationError!!.lowercase(), // Show error state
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
                validationError = null // Clear error on change
            },
            label = { Text("Height") },
            singleLine = true,
            isError = validationError != null && "height" in validationError!!.lowercase(), // Show error state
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
                .padding(top = 8.dp, bottom = 8.dp) // Added bottom padding
                .fillMaxWidth()
                .focusRequester(setNewSizeFR)
                .focusProperties {
                    previous = heightFR
                    next = widthFocusRequester
                }
        ) {
            Text("Resize Map")
        }

        // The Spacer below was in your original code.
        // If this view becomes scrollable and has more content, this spacer might just add to the scroll length.
        // It's fine for now.
        // Spacer(modifier = Modifier.height(16.dp))
    }


    // LaunchedEffect for initial focus.
    // Keying it with `tileMap` ensures it runs if the map instance changes,
    // though for initial focus on first appearance, `Unit` is also common.
    // Consider if you always want to refocus when the tileMap object changes.
    LaunchedEffect(key1 = tileMap, key2 = Unit) { // Added key2 = Unit to ensure it runs on initial composition.
        // Or just LaunchedEffect(Unit) if you only want focus on the very first composition of this view.
        println("MapPropertiesView: Attempting to request focus for width TextField...")
        try {
            widthFocusRequester.requestFocus()
            println("MapPropertiesView: Successfully called requestFocus for width TextField.")
        } catch (e: Exception) {
            println("MapPropertiesView: Error during requestFocus: ${e.message}")
        }
    }
}

// Your handleTabNavigation function remains unchanged and is good.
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
