package org.menagerie.tilemap.util


import org.menagerie.tilemap.model.DEFAULT_PROJECT_NAME
import org.menagerie.tilemap.model.MapProject
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.IOException

actual fun saveProject(
    currentFilePath: String?,
    project: MapProject,
    forceDialog: Boolean,
): String? {
    val pathSelected: String?

    if (forceDialog || currentFilePath == null) {
        val dialog = FileDialog(null as Frame?, "Save Map Project", FileDialog.SAVE)
        dialog.file = currentFilePath ?: DEFAULT_PROJECT_NAME.plus(".mapany") // Suggest current name or a default
        dialog.isVisible = true

        val selectedFile = dialog.file
        val selectedDirectory = dialog.directory

        pathSelected = if (selectedFile != null && selectedDirectory != null) {
            File(selectedDirectory, selectedFile).absolutePath
        } else {
            println("Save operation cancelled by user.")
            return null // User cancelled the dialog
        }
    } else {
        pathSelected = currentFilePath // Save directly to the current path
    }

    return try {
        val jsonString = AppJson.encodeToString(project) // Assumes AppJson is available from commonMain
        val file = File(pathSelected)
        file.parentFile?.mkdirs() // Create parent directories if they don't exist
        file.writeText(jsonString)
        println("Project saved to: $pathSelected")
        pathSelected // Return the path where the file was saved
    } catch (e: Exception) {
        println("Error saving project to $pathSelected: ${e.message}")
        e.printStackTrace()
        null // Return null on failure
    }
}


actual fun loadProject(
    filePath: String, // Potentially used for initial directory, or ignored
    onProjectLoaded: (MapProject) -> Unit
) {
    val dialog = FileDialog(null as Frame?, "Load Map Project", FileDialog.LOAD)
    dialog.isVisible = true

    val selectedFile = dialog.file
    val selectedDirectory = dialog.directory

    if (selectedFile != null && selectedDirectory != null) {
        val loadPath = File(selectedDirectory, selectedFile).absolutePath
        try {
            val file = File(loadPath)
            if (!file.exists() || !file.canRead()) {
                println("File not found or not readable: $loadPath")
                // Consider an onError callback if you add one to the expect fun
                return
            }
            val jsonString = file.readText()
            val project = AppJson.decodeFromString<MapProject>(jsonString)
            onProjectLoaded(project)
            println("Project loaded from: $loadPath")
        } catch (e: Exception) {
            println("Error loading project from $loadPath: ${e.message}")
            e.printStackTrace()
            // Consider an onError callback
        }
    } else {
        println("Load operation cancelled by user.")
        // Consider an onCancel or onError callback
    }
}

actual fun readTextContentsFromResource(
    resourceIdentifier: String,
    onTextRead: (String) -> Unit,
    onError: (String) -> Unit
) {
    try {
        val file = File(resourceIdentifier)
        if (file.exists() && file.canRead()) {
            val textContent = file.readText()
            onTextRead(textContent)
        } else {
            val errorMessage = "File not found, not readable, or is a directory: $resourceIdentifier"
            println(errorMessage) // Optional: log to console
            onError(errorMessage)
        }
    } catch (e: IOException) {
        val errorMessage = "Error reading file '$resourceIdentifier': ${e.message}"
        println(errorMessage) // Optional: log to console
        e.printStackTrace() // Optional: log stack trace
        onError(errorMessage)
    } catch (e: Exception) { // Catch any other unexpected errors
        val errorMessage = "An unexpected error occurred while reading file '$resourceIdentifier': ${e.message}"
        println(errorMessage) // Optional: log to console
        e.printStackTrace() // Optional: log stack trace
        onError(errorMessage)
    }
}


actual object PlatformContextProvider {
    actual fun getApplicationContext(): Any? {
        TODO("Not yet implemented")
    }
}