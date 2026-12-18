package io.github.skeilson.captionkit.mobile.engine

import android.content.res.AssetManager
import android.os.SystemClock
import com.k2fsa.sherpa.onnx.EndpointConfig
import com.k2fsa.sherpa.onnx.EndpointRule
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineStream
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import io.github.skeilson.captionkit.mobile.BuildConfig

/**
 * The streaming speech recognizer (sherpa-onnx), loaded from the model
 * bundled in this build's assets.
 *
 * Not thread-safe: after loading, use it from one thread at a time.
 */
class SpeechEngine private constructor(
    private val recognizer: OnlineRecognizer,
    val threads: Int,
    val loadMillis: Long,
) {
    val label: String = BuildConfig.MODEL_LABEL

    fun newStream(): OnlineStream = recognizer.createStream()

    fun accept(stream: OnlineStream, samples: FloatArray) =
        stream.acceptWaveform(samples, SAMPLE_RATE)

    /** Runs the model on whatever audio is ready. */
    fun decodeAvailable(stream: OnlineStream) {
        while (recognizer.isReady(stream)) {
            recognizer.decode(stream)
        }
    }

    fun text(stream: OnlineStream): String = recognizer.getResult(stream).text

    /** True once the speaker has paused long enough to end the current line. */
    fun isEndpoint(stream: OnlineStream): Boolean = recognizer.isEndpoint(stream)

    fun reset(stream: OnlineStream) = recognizer.reset(stream)

    fun release() = recognizer.release()

    companion object {
        const val SAMPLE_RATE = 16_000
        private const val MODEL_DIR = "model"

        /** Loads the model. Slow (seconds for the large model): call off the main thread. */
        fun load(assets: AssetManager, threads: Int): SpeechEngine {
            val started = SystemClock.elapsedRealtime()
            val config = OnlineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
                modelConfig = OnlineModelConfig(
                    transducer = OnlineTransducerModelConfig(
                        encoder = "$MODEL_DIR/encoder.onnx",
                        decoder = "$MODEL_DIR/decoder.onnx",
                        joiner = "$MODEL_DIR/joiner.onnx",
                    ),
                    tokens = "$MODEL_DIR/tokens.txt",
                    numThreads = threads,
                    modelType = BuildConfig.MODEL_TYPE,
                ),
                // When a caption line ends. Shorter than sherpa-onnx's defaults
                // so lines settle quickly, which suits reading captions.
                endpointConfig = EndpointConfig(
                    // Long silence with nothing said: end the (empty) line.
                    rule1 = EndpointRule(false, 2.4f, 0.0f),
                    // A pause after speech: end the line.
                    rule2 = EndpointRule(true, 0.8f, 0.0f),
                    // Someone talking without pausing: break the line anyway.
                    rule3 = EndpointRule(false, 0.0f, 15.0f),
                ),
                enableEndpoint = true,
                decodingMethod = "greedy_search",
            )
            val recognizer = OnlineRecognizer(assetManager = assets, config = config)
            return SpeechEngine(recognizer, threads, SystemClock.elapsedRealtime() - started)
        }

        /** Checks the model files are present, so a broken build fails with a clear message. */
        fun missingModelFiles(assets: AssetManager): List<String> {
            val present = assets.list(MODEL_DIR)?.toSet() ?: emptySet()
            return listOf("encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt")
                .filterNot { it in present }
        }
    }
}
