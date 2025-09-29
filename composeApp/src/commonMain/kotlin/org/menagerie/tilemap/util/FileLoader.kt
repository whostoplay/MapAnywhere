package org.menagerie.tilemap.util

import kotlinx.serialization.json.Json
import org.menagerie.tilemap.model.MapProject // Import for MapProject

/**
 * Saves a MapProject.
 *
 * If [currentFilePath] is provided and [forceDialog] is false, it attempts to save to this path directly
 * (if supported by the platform, otherwise it may still show a dialog).
 * If [currentFilePath] is null, or if [forceDialog] is true, it prompts the user with a save dialog.
 * The [currentFilePath] (if not null) or a default name can be used as a suggestion in the dialog.
 *
 * @param currentFilePath The current known path to the file, or null if not yet saved/known.
 *                        This can be used for direct saving or as a suggestion in the dialog.
 * @param project The MapProject object to save.
 * @param forceDialog If true, always shows a save dialog (intended for "Save As..." functionality).
 *                    If false, attempts to save to [currentFilePath] if provided and non-null
 *                    (intended for "Save" functionality), otherwise shows a save dialog (for initial save).
 * @return The absolute path to where the project was saved as a String, or null if the operation was cancelled or failed.
 */
expect fun saveProject(currentFilePath: String?, project: MapProject, forceDialog: Boolean): String?


/**
 * Loads a MapProject from the specified file path.
 *
 * @param filePath The platform-specific path to the file from which the project should be loaded.
 * @return The loaded MapProject object, or null if loading failed or the file does not exist.
 */
expect fun loadProject(filePath: String, onProjectLoaded: (MapProject) -> Unit)

/**
 * Reads text content from a given resource identifier (file path or URI string).
 * The platform-specific implementation will handle how to access and read this resource.
 *
 * @param resourceIdentifier The string representing the resource (e.g., file path on JVM, content URI string on Android).
 * @param onTextRead Callback invoked with the text content if successfully read.
 * @param onError Callback invoked with an error message if reading fails.
 */
expect fun readTextContentsFromResource(
    resourceIdentifier: String,
    onTextRead: (textContent: String) -> Unit,
    onError: (errorMessage: String) -> Unit
)

/**
 * Provides access to a platform-specific context object.
 * On Android, this will be the ApplicationContext.
 * On other platforms, it might be null or a different type of context if needed.
 */
expect object PlatformContextProvider {
    fun getApplicationContext(): Any?
}

val AppJson = Json {
    prettyPrint = true
    isLenient = true
    ignoreUnknownKeys = true
    encodeDefaults = true
}