package org.menagerie.tilemap.util

import android.content.Context
import android.net.Uri
import android.util.Log
import org.menagerie.tilemap.model.MapProject
import java.io.File
import androidx.core.net.toUri
import java.io.BufferedReader
import java.io.InputStreamReader

actual fun saveProject(
    currentFilePath: String?,
    project: MapProject,
    forceDialog: Boolean,
): String? {
    try {
        if (forceDialog) {
            Log.w("FileLoader.android", "saveProject called with forceDialog=true. Android cannot show a synchronous file picker for 'Save As'. Returning null. The ViewModel should handle user path selection using Android's Storage Access Framework if a new path is required.")
            return null
        }

        if (currentFilePath == null) {
            Log.w("FileLoader.android", "saveProject called with currentFilePath=null and forceDialog=false (Initial Save). Android cannot show a synchronous file picker. Returning null. The ViewModel should handle user path selection using Android's Storage Access Framework for the initial save.")
            return null
        }

        // At this point, forceDialog is false and currentFilePath is not null.
        // This is a "Save" operation to an existing path.
        // At this point, forceDialog is false and currentFilePath is not null.
        // This is a "Save" operation. Resolve the path for Android.
        val resolvedFile: File
        val androidContext = PlatformContextProvider.getApplicationContext() as? Context
        if (androidContext == null) {
            Log.e("FileLoader.android", "Android Context not available in saveProject. Cannot save.")
            return null
        }

        val jsonString = AppJson.encodeToString(project)

        if (currentFilePath.startsWith("content://")) {
            // Handle content URI (from SAF)
            try {
                val contentUri = currentFilePath.toUri()
                androidContext.contentResolver.openOutputStream(contentUri)?.use { outputStream ->
                    outputStream.writer().use { writer ->
                        writer.write(jsonString)
                    }
                } ?: run {
                    Log.e("FileLoader.android", "Failed to open output stream for content URI: $currentFilePath")
                    return null // Indicate failure
                }
                Log.i("FileLoader.android", "Project saved successfully to content URI: $currentFilePath")
                return currentFilePath // Return the URI string on success
            } catch (e: Exception) {
                Log.e("FileLoader.android", "Error saving to content URI '$currentFilePath': ${e.message}", e)
                return null // Indicate failure
            }
        } else {
            // Handle file path (existing logic: absolute path or relative to internal storage)
            val resolvedFile: File
            val inputFile = File(currentFilePath)
            if (inputFile.isAbsolute) {
                // If currentFilePath is already an absolute path, use it directly.
                resolvedFile = inputFile
            } else {
                // If currentFilePath is not absolute (e.g., just "MyProject.mapany"),
                // save it to the app's internal files directory.
                resolvedFile = File(androidContext.filesDir, currentFilePath)
                Log.i("FileLoader.android", "Provided path was relative. Resolving to app-specific internal storage: ${resolvedFile.absolutePath}")
            }

            // Ensure parent directories exist for the resolved path.
            resolvedFile.parentFile?.mkdirs()
            resolvedFile.writeText(jsonString)
            Log.i("FileLoader.android", "Project saved successfully to file: ${resolvedFile.absolutePath}")
            return resolvedFile.absolutePath // Return the actual absolute path on success
        }



    } catch (e: Exception) {
        Log.e("FileLoader.android", "Error during saveProject(currentFilePath=$currentFilePath, forceDialog=$forceDialog): ${e.message}", e)
        return null // Return null on failure
    }
}


actual fun loadProject(
    filePath: String, // Note: For Android file picking, this path is not used to initiate the picker.
    onProjectLoaded: (MapProject) -> Unit
) {
    Log.i("FileLoader.android", "loadProject called with URI string: $filePath")

    readTextContentsFromResource(
        resourceIdentifier = filePath,
        onTextRead = { jsonString ->
            try {
                val project = AppJson.decodeFromString<MapProject>(jsonString)
                onProjectLoaded(project)
                Log.i("FileLoader.android", "Successfully decoded and loaded project from URI: $filePath")
            } catch (e: Exception) { // kotlinx.serialization.SerializationException is more specific if preferred
                Log.e("FileLoader.android", "Failed to deserialize project JSON from URI '$filePath': ${e.message}", e)
                // Optionally, you might want to introduce an onError callback to loadProject
                // to propagate this failure more formally to the ViewModel.
                // For now, it logs the error, and onProjectLoaded will not be called.
            }
        },
        onError = { errorMessage ->
            Log.e("FileLoader.android", "Failed to read content from URI '$filePath': $errorMessage")
            // Optionally, propagate this error via an onError callback for loadProject.
        }
    )
}


actual fun readTextContentsFromResource(
    resourceIdentifier: String,
    onTextRead: (String) -> Unit,
    onError: (String) -> Unit
) {
    val androidContext: Context? = PlatformContextProvider.getApplicationContext() as? Context

    if (androidContext == null) {
        val errorMessage = "Android Context not available in readTextContentsFromResource. Please configure Context access."
        Log.e("FileLoader.android", errorMessage)
        onError(errorMessage)
        return
    }

    try {
        val contentUri = resourceIdentifier.toUri()
        androidContext.contentResolver.openInputStream(contentUri)?.use { inputStream ->
            BufferedReader(InputStreamReader(inputStream)).use { reader ->
                val stringBuilder = StringBuilder()
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    stringBuilder.append(line).append('\n')
                }
                // If content was read, remove the last appended newline character.
                // If the file was empty, stringBuilder will be empty.
                val resultText = if (stringBuilder.isNotEmpty()) {
                    stringBuilder.substring(0, stringBuilder.length - 1)
                } else {
                    "" // Handle empty file case
                }
                onTextRead(resultText)
            }
        } ?: run {
            // This block executes if openInputStream returns null
            val errorMessage = "Failed to open input stream for URI: $resourceIdentifier. Check URI and permissions."
            Log.e("FileLoader.android", errorMessage)
            onError(errorMessage)
        }
    } catch (e: Exception) {
        val errorMessage = "Error reading text from resource '$resourceIdentifier': ${e.message}"
        Log.e("FileLoader.android", errorMessage, e)
        onError(errorMessage)
    }
}

actual object PlatformContextProvider {
    private var appContext: Context? = null

    /**
     * Initializes the provider with the ApplicationContext.
     * This should be called once, typically from your Application.onCreate().
     */
    fun initialize(context: Context) {
        // Ensure we're using the application context to avoid leaks
        appContext = context.applicationContext
    }

    actual fun getApplicationContext(): Any? {
        if (appContext == null) {
            // Log or throw an error if the context hasn't been initialized.
            // This indicates a setup problem in the Android Application class.
            println("Error: PlatformContextProvider.getApplicationContext() called before initialize.")
        }
        return appContext
    }
}