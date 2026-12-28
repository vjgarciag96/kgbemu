package com.vicgarci.kgbem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vicgarci.kgbem.ppu.Frame

@Composable
fun App(
    frame: () -> Frame?,
    errorMessage: String?,
    onOpenRom: () -> Unit,
) {
    MaterialTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.primaryContainer)
                .safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LcdScreen(
                frame = frame,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
            if (errorMessage != null) {
                Text(errorMessage, color = MaterialTheme.colorScheme.error)
            }
            Button(onClick = onOpenRom) {
                Text(stringResource(R.string.open_rom))
            }
        }
    }
}

@Composable
@Preview
private fun AppPreview() {
    App(frame = { null }, errorMessage = null, onOpenRom = {})
}
