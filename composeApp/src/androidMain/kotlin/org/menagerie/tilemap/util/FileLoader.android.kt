package org.menagerie.tilemap.util

import android.util.Log
import org.menagerie.tilemap.model.MapProject
import java.io.File

actual fun saveProject(
    filePath: String,
    project: MapProject
): Boolean {
    return try {
        val jsonString = AppJson.encodeToString(project)

        val file = File(filePath)
        // Ensure parent directories exist, especially important on Android
        // if filePath is in app-specific storage or requires directory creation.
        file.parentFile?.mkdirs()
        file.writeText(jsonString)
        true
    } catch (e: Exception) {
        // Consider Android-specific logging, e.g., Log.e()
        e.printStackTrace()
        false
    }
}

actual fun loadProject(
    filePath: String,
    onProjectLoaded: (MapProject) -> Unit
) {
    try {
        val file = File(filePath)
        if (!file.exists() || !file.canRead()) {
            Log.w("FileLoader", "File not found or not readable: $filePath")
            return
        }
        val jsonString = file.readText()
        val project = AppJson.decodeFromString<MapProject>(jsonString)
        onProjectLoaded(project)
    } catch (e: Exception) {
        Log.e("FileLoader", "Error loading project from $filePath", e)
        e.printStackTrace()
    }
}