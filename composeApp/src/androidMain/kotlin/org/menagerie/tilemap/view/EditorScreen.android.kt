package org.menagerie.tilemap.view

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.collectLatest
import org.menagerie.tilemap.model.viewModel.TileMapEditorViewModel

@Composable
internal actual fun AndroidProjectFilePicker(viewModel: TileMapEditorViewModel) {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let {
                viewModel.processPickedProjectFile(it.toString())
            }
        }
    )

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"), // Or your specific MIME type
        onResult = { uri ->
            uri?.let {
                viewModel.saveProjectToUri(it.toString())
            }
        }
    )

    LaunchedEffect(viewModel) {
        viewModel.openFilePickerRequest.collectLatest {
            // Specify MIME types. For a custom project file, "*/*" is a common fallback.
            // Or use a specific one like "application/octet-stream" or "application/vnd.your-app-project".
            launcher.launch(arrayOf("*/*"))
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.saveAsFilePickerRequest.collectLatest { suggestedFileName ->
            // Ensure a non-null name is passed to the CreateDocument contract.
            // If suggestedFileName is null, use a default like "Untitled.mapany".
            saveLauncher.launch(suggestedFileName ?: "Untitled.mapany")
        }
    }
}