package app.absentmotion.tts

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

internal class MeiteiNoise(seed: Int = MeiteiLonMeta.SEED) {
    private val s = IntArray(4)
    private var spare: Double? = null
    private var state: Int = seed

    init {
        for (i in 0 until 4) s[i] = nextSeed()
    }

    private fun nextSeed(): Int {
        state += 0x9e3779b9.toInt()
        var z = state
        z = (z xor (z ushr 16)) * 0x85ebca6b.toInt()
        z = (z xor (z ushr 13)) * 0xc2b2ae35.toInt()
        return z xor (z ushr 16)
    }

    fun uint32(): Long {
        val s1 = s[1]
        val x = s1 * 5
        val r = ((x shl 7) or (x ushr 25)) * 9
        val t = s1 shl 9
        s[2] = s[2] xor s[0]
        s[3] = s[3] xor s[1]
        s[1] = s[1] xor s[2]
        s[0] = s[0] xor s[3]
        s[2] = s[2] xor t
        s[3] = (s[3] shl 11) or (s[3] ushr 21)
        return r.toLong() and 0xFFFFFFFFL
    }

    fun uniform(): Double = (uint32() + 0.5) / 4294967296.0

    fun normal(): Double {
        val held = spare
        if (held != null) {
            spare = null
            return held
        }
        val r = sqrt(-2.0 * ln(uniform()))
        val a = 2.0 * PI * uniform()
        spare = r * sin(a)
        return r * cos(a)
    }

    fun normals(n: Int, scale: Double = 1.0): FloatArray = FloatArray(n) { (normal() * scale).toFloat() }
}

internal class MeiteiLonEngine(private val modelDir: File) : AutoCloseable {
    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()
    private val sessions = HashMap<String, OrtSession>()
    private val lock = Any()
    private val closeLock = Any()
    @Volatile private var closed = false
    private val tokenizer = MeiteiLonFrontend.Tokenizer(MeiteiLonMeta.SYMBOLS)

    init {
        runCatching { env.setTelemetry(false) }
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
        try {
            for (name in GRAPHS) {
                val file = File(modelDir, "$name.onnx")
                check(file.isFile) { "The voice model file $name.onnx is missing" }
                OrtSession.SessionOptions().use { options ->
                    options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                    options.setIntraOpNumThreads(threads)
                    options.setInterOpNumThreads(1)
                    sessions[name] = env.createSession(file.absolutePath, options)
                }
            }
        } catch (e: Throwable) {
            for (session in sessions.values) runCatching { session.close() }
            sessions.clear()
            throw e
        }
    }

    fun synthesize(
        text: String,
        speaker: String = "F",
        style: String = "NEWS",
        lengthScale: Float = 1f,
        nSteps: Int = CPU_STEPS,
        seed: Int = MeiteiLonMeta.SEED,
        onProgress: (Int) -> Unit = {},
        active: () -> Unit = {},
    ): FloatArray = synchronized(lock) {
        check(!closed) { "The voice has been closed" }
        val speakerIndex = MeiteiLonMeta.SPEAKERS.indexOfFirst { it.equals(speaker, ignoreCase = true) }
        check(speakerIndex >= 0) { "Unknown speaker $speaker" }
        val styleIndex = MeiteiLonMeta.STYLES.indexOfFirst { it.equals(style, ignoreCase = true) }
        check(styleIndex >= 0) { "Unknown style $style" }
        val normalized = MeiteiLonFrontend.normalizeText(text)
        val sentences = MeiteiLonFrontend.splitSentences(normalized)
        check(sentences.isNotEmpty()) { "No Meitei Mayek words found in the text" }
        val noise = MeiteiNoise(seed)
        val parts = ArrayList<FloatArray>()
        onProgress(0)
        for ((index, sentence) in sentences.withIndex()) {
            active()
            val result = sentence(sentence.text, speakerIndex, styleIndex, noise, nSteps, lengthScale, active) { step, total ->
                val fraction = (index + 0.85f * step / total) / sentences.size
                onProgress((fraction * 100f).toInt().coerceIn(0, 99))
            }
            active()
            onProgress((((index + 0.85f) / sentences.size) * 100f).toInt().coerceIn(0, 99))
            parts.add(vocode(result.mel, result.frames))
            if (index < sentences.size - 1) {
                val pause = floor(sentence.pause * MeiteiLonMeta.SAMPLE_RATE).toInt()
                if (pause > 0) parts.add(FloatArray(pause))
            }
            onProgress((((index + 1f) / sentences.size) * 100f).toInt().coerceIn(0, 100))
        }
        val total = parts.sumOf { it.size }
        val samples = FloatArray(total)
        var offset = 0
        for (part in parts) {
            part.copyInto(samples, offset)
            offset += part.size
        }
        samples
    }

    private class SentenceResult(val mel: FloatArray, val frames: Int)

    private fun sentence(
        normalized: NormalizedText,
        speaker: Int,
        style: Int,
        noise: MeiteiNoise,
        nSteps: Int,
        lengthScale: Float,
        active: () -> Unit,
        onStep: (Int, Int) -> Unit,
    ): SentenceResult {
        val tok = tokenizer.tokenize(normalized)
        val n = tok.length
        val tokenShape = longArrayOf(1, n.toLong())
        val textFeeds = HashMap<String, Feed>()
        textFeeds["sym"] = Feed.I64(tok.sym.toLongs(), tokenShape)
        textFeeds["role"] = Feed.I64(tok.role.toLongs(), tokenShape)
        textFeeds["sylpos"] = Feed.I64(tok.sylpos.toLongs(), tokenShape)
        textFeeds["tone_mark"] = Feed.I64(tok.toneMark.toLongs(), tokenShape)
        textFeeds["syl_idx"] = Feed.I64(tok.sylIdx.toLongs(), tokenShape)
        textFeeds["word_idx"] = Feed.I64(tok.wordIdx.toLongs(), tokenShape)
        textFeeds["speaker"] = Feed.I64(longArrayOf(speaker.toLong()), longArrayOf(1))
        textFeeds["style"] = Feed.I64(longArrayOf(style.toLong()), longArrayOf(1))
        textFeeds["length_scale"] = Feed.F32(floatArrayOf(lengthScale), longArrayOf(1))

        val text = runGraph("text", textFeeds, listOf("durations", "hp", "mu_x", "g"))
        val durations = text.getValue("durations")
        val frames = ArrayList<Long>()
        for (i in 0 until n) {
            val count = Math.round(durations.data[i])
            for (k in 0 until count) frames.add(i.toLong())
        }
        val t = frames.size
        check(t > 0) { "The voice made no frames" }
        val syllables = maxOf(tok.nSyllables, 1)
        val points = MeiteiLonMeta.N_POINTS
        val rawProsodyNoise = noise.normals(syllables * points)
        val prosodyNoise = FloatArray(rawProsodyNoise.size) { (rawProsodyNoise[it] * MeiteiLonMeta.PROSODY_TEMPERATURE).toFloat() }
        val frameVector = FloatArray(t) { it.toFloat() }

        val prosodyFeeds = HashMap<String, Feed>()
        prosodyFeeds["hp"] = text.getValue("hp").feed()
        prosodyFeeds["mu_x"] = text.getValue("mu_x").feed()
        prosodyFeeds["g"] = text.getValue("g").feed()
        prosodyFeeds["durations"] = durations.feed()
        prosodyFeeds["role"] = textFeeds.getValue("role")
        prosodyFeeds["syl_idx"] = textFeeds.getValue("syl_idx")
        prosodyFeeds["frame_token"] = Feed.I64(frames.toLongArray(), longArrayOf(t.toLong()))
        prosodyFeeds["frames"] = Feed.F32(frameVector, longArrayOf(t.toLong()))
        prosodyFeeds["noise"] = Feed.F32(prosodyNoise, longArrayOf(1, syllables.toLong(), points.toLong()))
        val prosody = runGraph("prosody", prosodyFeeds, listOf("mu_y", "c", "g_dec"))

        val mels = MeiteiLonMeta.N_MELS
        val rawMelNoise = noise.normals(mels * t)
        var x = FloatArray(rawMelNoise.size) { (rawMelNoise[it] * MeiteiLonMeta.TEMPERATURE).toFloat() }
        val times = timeGrid(nSteps)
        val guidance = floatArrayOf(MeiteiLonMeta.GUIDANCE.toFloat())
        for (step in 0 until nSteps) {
            active()
            val flowFeeds = HashMap<String, Feed>()
            flowFeeds["x"] = Feed.F32(x, longArrayOf(1, mels.toLong(), t.toLong()))
            flowFeeds["mu"] = prosody.getValue("mu_y").feed()
            flowFeeds["c"] = prosody.getValue("c").feed()
            flowFeeds["g"] = prosody.getValue("g_dec").feed()
            flowFeeds["t"] = Feed.F32(floatArrayOf(times[step]), longArrayOf(1))
            flowFeeds["dt"] = Feed.F32(floatArrayOf((times[step + 1].toDouble() - times[step].toDouble()).toFloat()), longArrayOf(1))
            flowFeeds["w"] = Feed.F32(guidance, longArrayOf(1))
            x = runGraph("flow", flowFeeds, listOf("x_next")).getValue("x_next").data
            onStep(step + 1, nSteps)
        }

        val mel = FloatArray(mels * t)
        for (band in 0 until mels) {
            val standardDeviation = MeiteiLonMeta.MEL_STD[band]
            val mean = MeiteiLonMeta.MEL_MEAN[band]
            for (frame in 0 until t) mel[band * t + frame] = (x[band * t + frame] * standardDeviation + mean).toFloat()
        }
        return SentenceResult(mel, t)
    }

    private fun vocode(mel: FloatArray, frames: Int): FloatArray {
        val feeds = mapOf("mel" to Feed.F32(mel, longArrayOf(1, MeiteiLonMeta.N_MELS.toLong(), frames.toLong())))
        return runGraph("vocoder", feeds, listOf("wav")).getValue("wav").data
    }

    private fun timeGrid(n: Int): FloatArray {
        val sway = MeiteiLonMeta.SWAY
        return FloatArray(n + 1) { i ->
            val v = i.toDouble() / n
            (if (sway != 0.0) v + sway * (cos(0.5 * PI * v) - 1.0 + v) else v).toFloat()
        }
    }

    private sealed interface Feed {
        fun create(env: OrtEnvironment): OnnxTensor

        data class F32(val data: FloatArray, val shape: LongArray) : Feed {
            override fun create(env: OrtEnvironment): OnnxTensor =
                OnnxTensor.createTensor(env, FloatBuffer.wrap(data), shape)
        }

        data class I64(val data: LongArray, val shape: LongArray) : Feed {
            override fun create(env: OrtEnvironment): OnnxTensor =
                OnnxTensor.createTensor(env, LongBuffer.wrap(data), shape)
        }
    }

    private class FloatResult(val data: FloatArray, val shape: LongArray) {
        fun feed(): Feed.F32 = Feed.F32(data, shape)
    }

    private fun runGraph(name: String, feeds: Map<String, Feed>, wanted: List<String>): Map<String, FloatResult> {
        val session = sessions[name] ?: error("The voice model $name is not loaded")
        val created = ArrayList<OnnxTensor>()
        try {
            val inputs = HashMap<String, OnnxTensor>()
            for (input in session.inputNames) {
                val feed = feeds[input] ?: error("The voice model $name needs $input")
                val tensor = feed.create(env)
                created.add(tensor)
                inputs[input] = tensor
            }
            session.run(inputs, LinkedHashSet(wanted)).use { result ->
                val outputs = HashMap<String, FloatResult>()
                for ((key, value) in result) {
                    if (key !in wanted) continue
                    val tensor = value as? OnnxTensor ?: error("The output $key is not a tensor")
                    val buffer = tensor.floatBuffer ?: error("The output $key is not float32")
                    val data = FloatArray(buffer.remaining())
                    buffer.get(data)
                    outputs[key] = FloatResult(data, tensor.info.shape)
                }
                for (key in wanted) check(key in outputs) { "The voice model made no $key" }
                return outputs
            }
        } finally {
            for (tensor in created) runCatching { tensor.close() }
        }
    }

    override fun close() {
        synchronized(closeLock) {
            if (closed) return
            closed = true
        }
        Thread {
            synchronized(lock) {
                for (session in sessions.values) runCatching { session.close() }
                sessions.clear()
            }
        }.apply { isDaemon = true; start() }
    }

    companion object {
        private val GRAPHS = listOf("text", "prosody", "flow", "vocoder")
        const val CPU_STEPS = 16
    }
}

private fun IntArray.toLongs(): LongArray = LongArray(size) { this[it].toLong() }
