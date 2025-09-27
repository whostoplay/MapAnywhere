package org.menagerie.tilemap.util

import org.menagerie.tilemap.model.MapProject
import java.io.File

actual fun saveProject(
    filePath: String,
    project: MapProject
): Boolean {
    return try {
        val jsonString = AppJson.encodeToString(project)

        val file = File(filePath)
        file.parentFile?.mkdirs() // Create parent directories if they don't exist
        file.writeText(jsonString)
        true
    } catch (e: Exception) {
       //TODO : Add Error Message Display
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
            //TODO : Add Error Message Display
            println("File not found or not readable: $filePath")
            return
        }
        val jsonString = file.readText()
        val project = AppJson.decodeFromString<MapProject>(jsonString) // Changed to use shared AppJson
        onProjectLoaded(project)
    } catch (e: Exception) {
        //TODO : Add Error Message Display
        println("Error loading project from $filePath: ${e.message}")
        e.printStackTrace()
    }
}