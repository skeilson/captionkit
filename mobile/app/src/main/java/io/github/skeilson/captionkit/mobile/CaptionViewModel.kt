package io.github.skeilson.captionkit.mobile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.skeilson.captionkit.mobile.engine.CaptionSession
import io.github.skeilson.captionkit.mobile.engine.SpeechEngine
import io.github.skeilson.captionkit.mobile.text.Corrections
import io.github.skeilson.captionkit.mobile.text.TextFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

data class CaptionLine(val id: Long, val time: String, val text: String)

data class UiState(
    val engineStatus: EngineStatus = EngineStatus.Loading,
    val listening: Boolean = false,
    val lines: List<CaptionLine> = emptyList(),
    val partial: String = "",
    val fontSizeSp: Int = Settings.DEFAULT_FONT_SIZE,
    val error: String? = null,
    // Diagnostics
    val levelDb: Float = -90f,
    val realTimeFactor: Float = 0f,
    val rawPartial: String = "",
    val loadMillis: Long = 0,
    val threads: Int = Settings.DEFAULT_THREADS,
    val correctionCount: Int = 0,
)

enum class EngineStatus { Loading, Ready, Failed }

class CaptionViewModel(app: Application) : AndroidViewModel(app), CaptionSession.Listener {

    private val settings = Settings(app)
    private val _state = MutableStateFlow(
        UiState(fontSizeSp = settings.fontSizeSp, threads = settings.threads)
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var engine: SpeechEngine? = null
    private var session: CaptionSession? = null

    @Volatile
    private var corrections: Corrections = Corrections.parse(settings.corrections)
    private var nextId = 0L
    private val timeFormat = DateFormat.getTimeInstance(DateFormat.SHORT)

    init {
        _state.update { it.copy(correctionCount = corrections.size) }
        loadEngine()
    }

    private fun loadEngine() {
        _state.update { it.copy(engineStatus = EngineStatus.Loading, error = null) }
        viewModelScope.launch(Dispatchers.Default) {
            val assets = getApplication<Application>().assets
            val missing = SpeechEngine.missingModelFiles(assets)
            if (missing.isNotEmpty()) {
                fail("This build has no speech model (missing ${missing.joinToString()}). " +
                    "Run scripts/fetch-native-deps.sh before building.")
                return@launch
            }
            try {
                val loaded = SpeechEngine.load(assets, settings.threads)
                engine = loaded
                session = CaptionSession(getApplication<Application>(), loaded, this@CaptionViewModel)
                _state.update {
                    it.copy(
                        engineStatus = EngineStatus.Ready,
                        loadMillis = loaded.loadMillis,
                        threads = loaded.threads,
                    )
                }
            } catch (e: IllegalArgumentException) {
                fail("The speech model failed to load: ${e.message}")
            } catch (e: LinkageError) {
                // UnsatisfiedLinkError: libsherpa-onnx-jni.so is missing or doesn't
                // match the vendored Kotlin API files.
                fail("The speech engine's native library couldn't load: ${e.message}")
            }
        }
    }

    private fun fail(message: String) {
        _state.update { it.copy(engineStatus = EngineStatus.Failed, error = message) }
    }

    fun start() {
        val current = session ?: return
        _state.update { it.copy(error = null) }
        if (current.start()) {
            _state.update { it.copy(listening = true) }
        }
    }

    fun stop() {
        val current = session ?: return
        _state.update { it.copy(listening = false) }
        // Joining the audio thread can take a moment; keep it off the main thread.
        viewModelScope.launch(Dispatchers.Default) { current.stop() }
    }

    fun clear() {
        _state.update { it.copy(lines = emptyList(), partial = "", rawPartial = "") }
    }

    fun changeFontSize(deltaSp: Int) {
        settings.fontSizeSp = settings.fontSizeSp + deltaSp
        _state.update { it.copy(fontSizeSp = settings.fontSizeSp) }
    }

    fun correctionsText(): String = settings.corrections

    fun saveCorrections(text: String) {
        settings.corrections = text
        corrections = Corrections.parse(text)
        _state.update { it.copy(correctionCount = corrections.size) }
    }

    fun threadsSetting(): Int = settings.threads

    /** Saves the thread count and reloads the model so it takes effect. */
    fun changeThreads(threads: Int) {
        if (threads == settings.threads) return
        settings.threads = threads
        viewModelScope.launch(Dispatchers.Default) {
            session?.stop()
            _state.update { it.copy(listening = false) }
            session = null
            engine?.release()
            engine = null
            loadEngine()
        }
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    private fun display(raw: String): String = corrections.apply(TextFormat.clean(raw))

    // CaptionSession.Listener: called on the audio thread. StateFlow is thread-safe.

    override fun onPartial(text: String) {
        _state.update { it.copy(partial = display(text), rawPartial = text) }
    }

    override fun onLine(text: String) {
        val line = CaptionLine(nextId++, timeFormat.format(Date()), display(text))
        _state.update { it.copy(lines = (it.lines + line).takeLast(MAX_LINES)) }
    }

    override fun onStats(stats: CaptionSession.Stats) {
        _state.update { it.copy(levelDb = stats.levelDb, realTimeFactor = stats.realTimeFactor) }
    }

    override fun onError(message: String) {
        _state.update { it.copy(listening = false, error = message) }
    }

    override fun onCleared() {
        // viewModelScope is already cancelled here, so clean up on a plain thread.
        val oldSession = session
        val oldEngine = engine
        session = null
        engine = null
        Thread({
            oldSession?.stop()
            oldEngine?.release()
        }, "caption-cleanup").start()
        super.onCleared()
    }

    private companion object {
        const val MAX_LINES = 500
    }
}
