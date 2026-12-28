package com.vicgarci.kgbem

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vicgarci.kgbem.loop.GameBoy
import com.vicgarci.kgbem.loop.GameLoop
import com.vicgarci.kgbem.ppu.Frame
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Holds the running game, so that it survives the activity being recreated, for example when the
 * screen rotates. The game runs only between [onForeground] and [onBackground].
 *
 * Everything here is called on the main thread; only the game loop runs on its own.
 */
class GameViewModel(application: Application) : AndroidViewModel(application) {

    /** The last frame the game drew. Written from the game loop's thread. */
    var frame by mutableStateOf<Frame?>(null)
        private set

    /** Why the last ROM did not load or stopped running. */
    var errorMessage by mutableStateOf<String?>(null)
        private set

    private var loop: GameLoop? = null
    private var loading: Job? = null
    private var inForeground = false

    /** Loads the ROM at [uri] and runs it in place of the current game, which goes on if this fails. */
    fun openRom(uri: Uri) {
        loading?.cancel()
        loading = viewModelScope.launch {
            try {
                val rom = withContext(Dispatchers.IO) { readRom(uri) }
                play(rom)
            } catch (e: IOException) {
                errorMessage = getString(R.string.error_reading_rom, e.message)
            } catch (e: SecurityException) {
                errorMessage = getString(R.string.error_reading_rom, e.message)
            } catch (e: IllegalArgumentException) {
                errorMessage = getString(R.string.error_unsupported_rom, e.message)
            }
        }
    }

    fun onNoFilePicker() {
        errorMessage = getString(R.string.error_no_file_picker)
    }

    fun onForeground() {
        inForeground = true
        loop?.start()
    }

    fun onBackground() {
        inForeground = false
        loop?.stop()
    }

    override fun onCleared() {
        loop?.stop()
    }

    private fun play(rom: ByteArray) {
        val gameBoy = GameBoy.withRom(rom, frameListener = { frame = it })
        loop?.stop()
        frame = null
        errorMessage = null
        loop = GameLoop(
            runFrame = gameBoy::runFrame,
            onFailure = { errorMessage = getString(R.string.error_game_stopped, it.message) },
        ).also { if (inForeground) it.start() }
    }

    private fun readRom(uri: Uri): ByteArray {
        val stream = getApplication<Application>().contentResolver.openInputStream(uri)
            ?: throw IOException("The file is not available")
        return stream.use { it.readAtMost(MAX_ROM_SIZE) }
    }

    /** Reads the whole stream, but fails rather than fill the memory if it is longer than [limit]. */
    private fun InputStream.readAtMost(limit: Int): ByteArray {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = read(buffer)
            if (count < 0) return bytes.toByteArray()
            bytes.write(buffer, 0, count)
            require(bytes.size() <= limit) { "The file is larger than any Game Boy ROM" }
        }
    }

    private fun getString(id: Int, vararg arguments: Any?): String =
        getApplication<Application>().getString(id, *arguments)

    private companion object {
        /** 8 MB, the largest size a cartridge header can declare. */
        const val MAX_ROM_SIZE = 8 * 1024 * 1024
    }
}
