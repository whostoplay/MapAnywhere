package org.menagerie.tilemap.util

import kotlinx.browser.document
import kotlinx.serialization.json.Json
import org.menagerie.tilemap.model.MapProject
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.url.URL
import org.w3c.files.Blob
import org.w3c.files.BlobPropertyBag
import org.w3c.files.FileReader


actual fun saveProject(
    filePath: String,
    project: MapProject
): Boolean {
    return try {
        val jsonString = AppJson.encodeToString(project)
        val array: JsArray<JsAny?> = JsArray()
        array[0] = jsonString.toJsString()

        val blob = Blob(blobParts = array, BlobPropertyBag(type = "application/json"))
        val url = URL.createObjectURL(blob)

        val anchor = document.createElement("a") as HTMLAnchorElement
        anchor.href = url
        anchor.download = filePath

        document.body?.appendChild(anchor)
        anchor.click()
        document.body?.removeChild(anchor)

        URL.revokeObjectURL(url)
        true
    } catch (e: Exception) {
        println("Error saving project to WasmJs: $e")
        e.printStackTrace()
        false
    }
}

actual fun loadProject(
    filePath: String,
    onProjectLoaded: (MapProject) -> Unit
) {
    val input = document.createElement("input") as HTMLInputElement
    input.type = "file"
    input.accept = ".mapany,application/json" // Suggest .mapany files, fallback to generic json

    input.onchange = { event ->
        val files = input.files
        if (files != null && files.length > 0) {
            val file = files.item(0) // Get the first selected file
            if (file != null) {
                val reader = FileReader()
                reader.onload = { loadEvent ->
                    try {
                        val jsonString = reader.result
                        if (jsonString != null) {
                            val project = AppJson.decodeFromString<MapProject>(jsonString.toString())
                            onProjectLoaded(project)
                        } else {
                            println("Error: File content (jsonString) is null after reading.")
                        }
                    } catch (e: Exception) {
                        println("Error parsing project JSON: $e")
                        e.printStackTrace()
                    }
                }
                reader.onerror = {
                    println("Error reading file: ${reader.error}")
                    // TODO: Consider calling an onError callback
                }
                reader.readAsText(file)
            }
        }
    }

    input.click() // Programmatically click the hidden input to open the file dialog

    println("File dialog opened. Project loading is asynchronous via callback.")
    // No return statement needed for Unit
}

