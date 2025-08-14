package org.menagerie.tilemap.util

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Color
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetAdapter
import java.awt.dnd.DropTargetDragEvent
import java.awt.dnd.DropTargetDropEvent
import java.io.File
import javax.imageio.ImageIO
import javax.swing.JPanel

@Composable
actual fun ImageDropArea(
    modifier: Modifier,
    onImageReceived: (ImageBitmap, ByteArray) -> Unit,
    onError: (String) -> Unit,
    content: @Composable (BoxScope.() -> Unit)
) {

    var isDragOver by remember { mutableStateOf(false) }

    val desktopModifier = if (isDragOver) {
        modifier.then(Modifier.background(androidx.compose.ui.graphics.Color.LightGray.copy(alpha = 0.5f)))
    } else {
        modifier
    }

    Box(modifier = desktopModifier) {

        Box(modifier = Modifier.fillMaxSize()) {
            this.content()
        }
        SwingPanel(
            factory = {
                val panel = JPanel().apply {
                    isOpaque = false
                    background = Color(0, 0, 0, 0)
                }
                panel.dropTarget = object : DropTarget(
                    panel,
                    DnDConstants.ACTION_COPY_OR_MOVE,
                    object : DropTargetAdapter() {
                        override fun dragEnter(dtde: DropTargetDragEvent?) {
                            super.dragEnter(dtde)
                            if (dtde?.isDataFlavorSupported(DataFlavor.javaFileListFlavor) == true) {
                                dtde.acceptDrag(DnDConstants.ACTION_COPY)
                                isDragOver = true
                            } else {
                                dtde?.rejectDrag()
                            }
                        }

                        override fun dragOver(dtde: DropTargetDragEvent?) {
                            super.dragOver(dtde)
                            if (dtde?.isDataFlavorSupported(DataFlavor.javaFileListFlavor) == true) {
                                dtde.acceptDrag(DnDConstants.ACTION_COPY)
                            } else {
                                dtde?.rejectDrag()
                            }
                        }

                        override fun dragExit(dte: java.awt.dnd.DropTargetEvent?) {
                            super.dragExit(dte)
                            isDragOver = false
                        }

                        override fun drop(dtde: DropTargetDropEvent) {
                            isDragOver = false
                            try {
                                dtde.acceptDrop(DnDConstants.ACTION_COPY)
                                val transferable = dtde.transferable

                                if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                                    val files = transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>
                                    val pngFile = files?.filterIsInstance<File>()
                                        ?.firstOrNull { it.extension.equals("png", ignoreCase = true) }

                                    if (pngFile != null) {
                                        CoroutineScope(Dispatchers.IO).launch {
                                            try {
                                                val imageData = pngFile.readBytes()
                                                val bufferedImage = ImageIO.read(pngFile)
                                                if (bufferedImage != null) {
                                                    val imageBitmap = bufferedImage.toComposeImageBitmap()
                                                    withContext(Dispatchers.Main) {
                                                        onImageReceived(imageBitmap, imageData)
                                                    }
                                                } else {
                                                    withContext(Dispatchers.Main) {
                                                        onError("Failed to decode PNG file.")
                                                    }
                                                }
                                            } catch (e: Exception) {
                                                withContext(Dispatchers.Main) {
                                                    onError("Error reading or processing file: ${e.message}")
                                                }
                                            }
                                        }
                                    } else {
                                        // Ensure onError is called on the main thread if it updates UI
                                        CoroutineScope(Dispatchers.Main).launch {
                                            onError("No PNG file found in drop.")
                                        }
                                    }
                                } else {
                                    CoroutineScope(Dispatchers.Main).launch {
                                        onError("Drop data not supported (not a file list).")
                                    }
                                }
                                dtde.dropComplete(true) // Signal success
                            } catch (e: Exception) {
                                CoroutineScope(Dispatchers.Main).launch {
                                    onError("Drop failed: ${e.message}")
                                }
                                dtde.dropComplete(false) // Signal failure
                            }
                        }
                    },
                    true
                ) {}
                panel
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}