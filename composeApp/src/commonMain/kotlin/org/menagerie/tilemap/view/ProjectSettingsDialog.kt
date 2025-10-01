package org.menagerie.tilemap.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.menagerie.tilemap.model.MapProject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectSettingsDialog(
    currentProject: MapProject,
    onDismissRequest: () -> Unit,
    onConfirm: (updatedProject: MapProject) -> Unit,
    isInitialSetupMode: Boolean // True for "Continue" button, false for "Apply" button
) {
    var projectNameState by remember(currentProject.projectName) {
        mutableStateOf(currentProject.projectName)
    }

    var optimizeOnExportState by remember(currentProject.optimizeOnExport) {
        mutableStateOf(currentProject.optimizeOnExport)
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text("Project Settings") },
        text = {
            Column {
                OutlinedTextField(
                    value = projectNameState,
                    onValueChange = { projectNameState = it },
                    label = { Text("Project Name") },
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Optimize Map Canvases on Export")
                    Switch(
                        checked = optimizeOnExportState,
                        onCheckedChange = { optimizeOnExportState = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val newProject = currentProject.copy(
                        projectName = projectNameState,
                        optimizeOnExport = optimizeOnExportState,
                    )
                    onConfirm(newProject)
                }
            ) {
                Text(if (isInitialSetupMode) "Continue" else "Apply")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismissRequest
            ) {
                Text("Cancel")
            }
        }
    )
}
