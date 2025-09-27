package org.menagerie.tilemap.util

import kotlinx.serialization.json.Json
import org.menagerie.tilemap.model.MapProject // Import for MapProject

/**
 * Saves a MapProject to the specified file path.
 *
 * @param filePath The platform-specific path to the file where the project should be saved.
 * @param project The MapProject object to save.
 * @return True if saving was successful, false otherwise.
 */
expect fun saveProject(filePath: String, project: MapProject): Boolean

/**
 * Loads a MapProject from the specified file path.
 *
 * @param filePath The platform-specific path to the file from which the project should be loaded.
 * @return The loaded MapProject object, or null if loading failed or the file does not exist.
 */
expect fun loadProject(filePath: String, onProjectLoaded: (MapProject) -> Unit)

val AppJson = Json {
    prettyPrint = true
    isLenient = true
    ignoreUnknownKeys = true // Good for loading, to be robust against older/newer file versions
    encodeDefaults = true    // Important for saving, ensures all fields are written even if default
}