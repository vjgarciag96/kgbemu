package com.vicgarci.kgbem

import android.content.ActivityNotFoundException
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {

    private val game: GameViewModel by viewModels()

    private val romPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) game.openRom(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            App(
                frame = { game.frame },
                errorMessage = game.errorMessage,
                onOpenRom = ::pickRom,
            )
        }
    }

    override fun onStart() {
        super.onStart()
        game.onForeground()
    }

    override fun onStop() {
        game.onBackground()
        super.onStop()
    }

    private fun pickRom() {
        try {
            // Game Boy ROMs have no registered MIME type to filter by.
            romPicker.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            game.onNoFilePicker()
        }
    }
}
