package io.github.skeilson.captionkit.mobile.engine

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Records from the microphone and feeds the audio to the speech engine on a
 * background thread, reporting results through [Listener].
 *
 * Audio is processed as it arrives and never stored or sent anywhere.
 */
class CaptionSession(
    private val context: Context,
    private val engine: SpeechEngine,
    private val listener: Listener,
) {
    interface Listener {
        /** The line currently being spoken; it may still change. */
        fun onPartial(text: String)

        /** A finished line. */
        fun onLine(text: String)

        /** About ten times a second, for the level meter and diagnostics. */
        fun onStats(stats: Stats)

        fun onError(message: String)
    }

    data class Stats(
        /** Input loudness in dBFS: 0 is the loudest possible, about -90 is silence. */
        val levelDb: Float,
        /** Processing time / audio time over the last few seconds. Below 1.0 keeps up. */
        val realTimeFactor: Float,
    )

    @Volatile
    private var running = false

    @Volatile
    private var thread: Thread? = null

    val isRunning: Boolean get() = running

    fun start(): Boolean {
        if (running) return true
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            listener.onError("Microphone permission is needed to show captions.")
            return false
        }
        // The engine isn't thread-safe: let a previous run finish its last decode first.
        thread?.join()
        val record = createRecorder() ?: return false
        running = true
        thread = Thread({ captureLoop(record) }, "caption-audio").apply { start() }
        return true
    }

    /**
     * Stops recording and waits for the audio thread to finish, so the engine
     * is free afterwards. Usually quick (one 100 ms read), but call it off the
     * main thread.
     */
    fun stop() {
        running = false
        thread?.join()
    }

    // The permission is checked in start() just before this is called.
    @SuppressLint("MissingPermission")
    private fun createRecorder(): AudioRecord? {
        val minBytes = AudioRecord.getMinBufferSize(
            SpeechEngine.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBytes <= 0) {
            listener.onError("This device can't record at 16 kHz mono.")
            return null
        }
        // Room for half a second of audio, so a slow decode doesn't drop samples.
        val bufferBytes = max(minBytes, SpeechEngine.SAMPLE_RATE)
        return try {
            val record = AudioRecord(
                // Tuned for speech recognition: no noise suppression or automatic
                // gain that would distort the signal the model was trained on.
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SpeechEngine.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes,
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                record.release()
                listener.onError("Couldn't open the microphone. Is another app using it?")
                null
            } else {
                record
            }
        } catch (e: IllegalArgumentException) {
            listener.onError("Couldn't open the microphone: ${e.message}")
            null
        } catch (e: SecurityException) {
            listener.onError("Microphone access was denied.")
            null
        }
    }

    private fun captureLoop(record: AudioRecord) {
        val stream = engine.newStream()
        val buffer = ShortArray(SpeechEngine.SAMPLE_RATE / 10) // 100 ms
        var lastText = ""
        // Rolling totals for the real-time factor, reset every few seconds.
        var audioMs = 0L
        var decodeMs = 0L
        var rtf = 0f

        try {
            record.startRecording()
            while (running) {
                val count = record.read(buffer, 0, buffer.size)
                if (count < 0) {
                    listener.onError("The microphone stopped responding (error $count).")
                    break
                }
                if (count == 0) continue

                val samples = FloatArray(count) { buffer[it] / 32768f }

                val started = SystemClock.elapsedRealtime()
                engine.accept(stream, samples)
                engine.decodeAvailable(stream)
                decodeMs += SystemClock.elapsedRealtime() - started
                audioMs += count * 1000L / SpeechEngine.SAMPLE_RATE
                if (audioMs >= RTF_WINDOW_MS) {
                    rtf = decodeMs.toFloat() / audioMs
                    audioMs = 0
                    decodeMs = 0
                }
                listener.onStats(Stats(levelDb(samples), rtf))

                val text = engine.text(stream).trim()
                if (engine.isEndpoint(stream)) {
                    if (text.isNotEmpty()) listener.onLine(text)
                    listener.onPartial("")
                    engine.reset(stream)
                    lastText = ""
                } else if (text != lastText) {
                    listener.onPartial(text)
                    lastText = text
                }
            }
            // Keep whatever was mid-sentence when the user pressed stop.
            if (lastText.isNotEmpty()) listener.onLine(lastText)
            listener.onPartial("")
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Recording failed", e)
            listener.onError("Recording failed: ${e.message}")
        } finally {
            running = false
            try {
                record.stop()
            } catch (e: IllegalStateException) {
                Log.w(TAG, "AudioRecord.stop failed", e)
            }
            record.release()
            stream.release()
        }
    }

    private fun levelDb(samples: FloatArray): Float {
        var sum = 0.0
        for (s in samples) sum += s * s
        val rms = sqrt(sum / samples.size)
        return if (rms <= 1e-9) -90f else max(-90f, (20 * log10(rms)).toFloat())
    }

    private companion object {
        const val TAG = "CaptionSession"
        const val RTF_WINDOW_MS = 3_000L
    }
}
