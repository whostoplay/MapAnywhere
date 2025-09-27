package org.menagerie.tilemap.util

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.menagerie.tilemap.ui.theme.MainTheme
import java.awt.BorderLayout
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetDragEvent
import java.awt.dnd.DropTargetDropEvent
import java.awt.dnd.DropTargetEvent
import java.awt.dnd.DropTargetListener
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.image.BufferedImage
import java.io.File
import java.io.IOException
import javax.imageio.ImageIO
import javax.swing.JPanel
import javax.swing.SwingUtilities
import androidx.compose.ui.graphics.Color as ComposeColor
import java.awt.Color as AwtColor

@Composable
internal actual fun ImageDropArea(
    modifier: Modifier,
    onImageReceived: (imageBitmap: ImageBitmap, name: String) -> Unit,
    onError: (message: String) -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    var isDragOver by remember { mutableStateOf(false) }
    val useDarkThemeForPanel = true

    val targetComposeBackgroundColor = remember { ComposeColor(0xFF000000) }

    val composeContentPanel = remember {
        ComposePanel().apply {
            isOpaque = false // Make AWT panel transparent
            background = AwtColor(0, 0, 0, 0)
        }
    }

    val hostPanel = remember {
        object : JPanel(BorderLayout()) {
            init {

                this.add(composeContentPanel, BorderLayout.CENTER)

                if (composeContentPanel.dropTarget != null) {
                    composeContentPanel.dropTarget = null
                }
                val dndListener = object : DropTargetListener {
                    override fun dragEnter(dtde: DropTargetDragEvent) {
                        if (dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                            dtde.acceptDrag(DnDConstants.ACTION_COPY)
                            isDragOver = true
                        } else {
                            dtde.rejectDrag()
                        }
                    }

                    override fun dragOver(dtde: DropTargetDragEvent) { /* No specific action needed */
                    }

                    override fun dropActionChanged(dtde: DropTargetDragEvent) {
                        if (dtde.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                            isDragOver = true
                        }
                    }

                    override fun dragExit(dte: DropTargetEvent) {
                        isDragOver = false
                    }

                    override fun drop(dtde: DropTargetDropEvent) {
                        isDragOver = false
                        dtde.acceptDrop(DnDConstants.ACTION_COPY)
                        try {
                            val transferable = dtde.transferable
                            if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                                @Suppress("UNCHECKED_CAST")
                                val files =
                                    transferable.getTransferData(DataFlavor.javaFileListFlavor) as? List<File>
                                if (!files.isNullOrEmpty()) {
                                    val file = files[0]
                                    if (file.extension.equals("png", ignoreCase = true)) {
                                        val bufferedImage: BufferedImage? = try {
                                            ImageIO.read(file)
                                        } catch (ioe: IOException) {
                                            onError("Error reading image file: ${file.name} - ${ioe.message}")
                                            null
                                        }
                                        if (bufferedImage != null) {
                                            onImageReceived(
                                                bufferedImage.toComposeImageBitmap(),
                                                file.name
                                            )
                                        } else {
                                            onError("Failed to decode PNG (null or unreadable bitmap): ${file.name}")
                                        }
                                    } else {
                                        onError("Unsupported file type (not a PNG): ${file.name}")
                                    }
                                } else {
                                    onError("No file found in drop event.")
                                }
                            } else {
                                onError("Unsupported data flavor in drop event.")
                            }
                        } catch (e: Exception) {
                            onError("Drop operation failed: ${e.message}")
                            e.printStackTrace()
                        } finally {
                            dtde.dropComplete(true)
                        }
                    }
                }
                this.dropTarget = DropTarget(this, DnDConstants.ACTION_COPY_OR_MOVE, dndListener, true, null)

                SwingUtilities.invokeLater {
                    if (composeContentPanel.dropTarget != null) {
                        // System.err.println("ImageDropArea Warning: ComposeContentPanel (child) still has an active DropTarget: ${composeContentPanel.dropTarget}")
                        composeContentPanel.dropTarget = null // Ensure it's null
                    }
                }
            }


            override fun paintComponent(g: Graphics) {

                super.paintComponent(g)

                if (isDragOver) {
                    val g2d = g.create() as? Graphics2D ?: return
                    try {
                        g2d.color = AwtColor(0, 255, 255, 100)
                        g2d.fillRect(0, 0, width, height)
                    } finally {
                        g2d.dispose()
                    }
                }
            }
        }.apply {
            isOpaque = false
            background = AwtColor(0, 0, 0, 0)
        }
    }

    LaunchedEffect(content, composeContentPanel.isVisible, useDarkThemeForPanel, targetComposeBackgroundColor) {
        if (composeContentPanel.isVisible) {
            composeContentPanel.setContent {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(targetComposeBackgroundColor)
                        .clickable {
                            // Get the parent Frame for the FileDialog using composeContentPanel
                            val parentFrame: Frame? = SwingUtilities.getWindowAncestor(composeContentPanel) as? Frame

                            val fileDialog = FileDialog(parentFrame, "Select PNG Image", FileDialog.LOAD)
                            fileDialog.file = "*.png" // Suggests PNG files
                            fileDialog.setFilenameFilter { _, name -> name.endsWith(".png", ignoreCase = true) } // Stricter filter
                            fileDialog.isVisible = true

                            val selectedFileDirectory = fileDialog.directory
                            val selectedFileName = fileDialog.file

                            if (selectedFileDirectory != null && selectedFileName != null) {
                                val file = File(selectedFileDirectory, selectedFileName)
                                if (file.extension.equals("png", ignoreCase = true)) {
                                    try {
                                        val bufferedImage: BufferedImage? = ImageIO.read(file)
                                        if (bufferedImage != null) {
                                            onImageReceived(bufferedImage.toComposeImageBitmap(), file.name)
                                        } else {
                                            onError("Failed to decode selected PNG (null or unreadable bitmap): ${file.name}")
                                        }
                                    } catch (ioe: IOException) {
                                        onError("Error reading selected image file: ${file.name} - ${ioe.message}")
                                    }
                                } else {
                                    onError("Unsupported file type selected (not a PNG): ${file.name}")
                                }
                            } else {
                                // User cancelled the dialog or no file was selected - no action needed.
                                println("ImageDropArea.jvm.kt: File dialog cancelled.")
                            }
                        }

                ) {

                    MainTheme(useDarkTheme = useDarkThemeForPanel) {
                        content()
                    }
                }
            }
            SwingUtilities.invokeLater {
                if (composeContentPanel.dropTarget != null) {
                    composeContentPanel.dropTarget = null
                }
            }
        }
    }

    DisposableEffect(composeContentPanel) {
        onDispose {
            if (composeContentPanel.dropTarget != null) {
                composeContentPanel.dropTarget = null
            }
        }
    }

    androidx.compose.ui.awt.SwingPanel(
        factory = { hostPanel },
        modifier = modifier
    )
}

