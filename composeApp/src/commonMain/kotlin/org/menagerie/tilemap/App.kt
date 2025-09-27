package org.menagerie.tilemap

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.menagerie.tilemap.ui.theme.MainTheme
import org.menagerie.tilemap.view.TileMapEditorView

@Composable
fun App() {
    MainTheme(useDarkTheme = true)  {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.primaryContainer)
                .safeContentPadding()
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TileMapEditorView()
        }
    }
}

@Preview
@Composable
fun AppPreview() {
    App()
}