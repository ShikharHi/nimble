package com.personalai.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.LongBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

/**
 * Optional local sentence embeddings. Weights are downloaded on demand, kept in private
 * app storage, verified before installation, and never sent to a remote inference service.
 */
class LocalEmbeddingEngine(context: Context) : AutoCloseable {
    fun interface DownloadListener { fun onProgress(percent: Int) }

    private val appContext = context.applicationContext
    private val directory = File(appContext.noBackupFilesDir, "embedding-models").apply { mkdirs() }
    private val modelFile = File(directory, "minilm-l6-v2-int8.onnx")
    private val vocabFile = File(directory, "minilm-vocab.txt")
    private var environment: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var tokenizer: WordPieceTokenizer? = null

    @Synchronized fun isInstalled(): Boolean =
        modelFile.isFile && modelFile.length() > 1024 * 1024L &&
            vocabFile.isFile && vocabFile.length() > 10_000L

    @Synchronized fun installedBytes(): Long =
        (if (modelFile.isFile) modelFile.length() else 0L) +
            (if (vocabFile.isFile) vocabFile.length() else 0L)

    @Synchronized @Throws(Exception::class)
    fun download(listener: DownloadListener?) {
        val modelPart = File(directory, modelFile.name + ".part")
        val vocabPart = File(directory, vocabFile.name + ".part")
        downloadFile(MODEL_URL, modelPart, listener, 0, 95)
        require(sha256(modelPart).equals(MODEL_SHA256, true)) {
            modelPart.delete()
            "The embedding model failed its integrity check."
        }
        downloadFile(VOCAB_URL, vocabPart, listener, 95, 5)
        require(vocabPart.length() > 10_000L) {
            vocabPart.delete()
            "The embedding tokenizer file is incomplete."
        }
        modelFile.delete()
        vocabFile.delete()
        if (!modelPart.renameTo(modelFile) || !vocabPart.renameTo(vocabFile)) {
            modelFile.delete(); vocabFile.delete()
            throw IllegalStateException("Could not install the embedding model.")
        }
        closeSession()
        tokenizer = null
        listener?.onProgress(100)
    }

    @Synchronized fun uninstall() {
        closeSession()
        tokenizer = null
        modelFile.delete()
        vocabFile.delete()
        File(directory, modelFile.name + ".part").delete()
        File(directory, vocabFile.name + ".part").delete()
    }

    private fun downloadFile(address: String, destination: File, listener: DownloadListener?,
                            startPercent: Int, percentSpan: Int) {
        val url = URL(address)
        require(url.protocol.equals("https", true)) { "Model downloads must use HTTPS." }
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 20_000
            connection.readTimeout = 60_000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "Nimble-Android/1.0")
            val status = connection.responseCode
            require(status in 200..299) { "Model download failed (HTTP $status)." }
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var received = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        received += count
                        require(received <= 100L * 1024L * 1024L) {
                            "Downloaded model file is unexpectedly large."
                        }
                        output.write(buffer, 0, count)
                        if (listener != null && total > 0) {
                            val fraction = ((received * 100L) / total).coerceAtMost(100L).toInt()
                            listener.onProgress(startPercent + fraction * percentSpan / 100)
                        }
                    }
                    output.fd.sync()
                }
            }
        } finally { connection.disconnect() }
    }

    @Synchronized @Throws(Exception::class)
    fun embed(text: String): FloatArray {
        check(isInstalled()) { "The local embedding model is not installed." }
        ensureSession()
        val activeSession = session ?: error("Embedding session could not be created.")
        val activeTokenizer = tokenizer ?: error("Embedding tokenizer could not be loaded.")
        val ids = activeTokenizer.encode(text, MAX_TOKENS)
        val mask = LongArray(MAX_TOKENS) { index -> if (ids[index] == activeTokenizer.padId.toLong()) 0L else 1L }
        val segments = LongArray(MAX_TOKENS)
        val inputInfo = activeSession.inputInfo
        val env = environment ?: OrtEnvironment.getEnvironment().also { environment = it }
        val inputs = linkedMapOf<String, OnnxTensor>()
        try {
            require("input_ids" in inputInfo) { "Embedding model is missing input_ids." }
            inputs["input_ids"] = OnnxTensor.createTensor(env, directLongBuffer(ids), longArrayOf(1, MAX_TOKENS.toLong()))
            if ("attention_mask" in inputInfo) {
                inputs["attention_mask"] = OnnxTensor.createTensor(environment, directLongBuffer(mask), longArrayOf(1, MAX_TOKENS.toLong()))
            }
            if ("token_type_ids" in inputInfo) {
                inputs["token_type_ids"] = OnnxTensor.createTensor(environment, directLongBuffer(segments), longArrayOf(1, MAX_TOKENS.toLong()))
            }
            activeSession.run(inputs).use { result ->
                require(result.size() > 0) { "Embedding model returned no output." }
                val vector = extractVector(result[0].value, mask)
                normalize(vector)
                return vector
            }
        } finally { inputs.values.forEach { it.close() } }
    }

    private fun ensureSession() {
        if (session != null && tokenizer != null) return
        val env = environment ?: OrtEnvironment.getEnvironment().also { environment = it }
        val options = OrtSession.SessionOptions()
        options.setIntraOpNumThreads(2)
        options.setInterOpNumThreads(1)
        try { session = env.createSession(modelFile.absolutePath, options) }
        finally { options.close() }
        tokenizer = WordPieceTokenizer(vocabFile)
    }

    private fun closeSession() {
        try { session?.close() } catch (_: Exception) { }
        session = null
    }

    @Synchronized override fun close() {
        closeSession()
        // OrtEnvironment is a process-wide singleton and must not be closed per screen.
        environment = null
        tokenizer = null
    }

    private class WordPieceTokenizer(file: File) {
        private val vocabulary = HashMap<String, Int>()
        val padId: Int
        private val unknownId: Int
        private val clsId: Int
        private val sepId: Int

        init {
            BufferedReader(InputStreamReader(FileInputStream(file), StandardCharsets.UTF_8)).useLines { lines ->
                lines.forEachIndexed { index, token -> vocabulary[token.trim()] = index }
            }
            padId = required("[PAD]")
            unknownId = required("[UNK]")
            clsId = required("[CLS]")
            sepId = required("[SEP]")
        }

        fun encode(input: String, length: Int): LongArray {
            val tokens = mutableListOf<Int>()
            tokens += clsId
            val normalized = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
            TOKEN_PATTERN.findAll(normalized).forEach { match ->
                if (tokens.size >= length - 1) return@forEach
                val token = match.value
                if (token.isBlank()) return@forEach
                if (token.length > 100) { tokens += unknownId; return@forEach }
                var start = 0
                val pieces = mutableListOf<Int>()
                var failed = false
                while (start < token.length) {
                    var end = token.length
                    var found: Int? = null
                    while (start < end) {
                        var part = token.substring(start, end)
                        if (start > 0) part = "##$part"
                        found = vocabulary[part]
                        if (found != null) break
                        end--
                    }
                    if (found == null) { failed = true; break }
                    pieces += found
                    start = end
                }
                if (failed) tokens += unknownId
                else pieces.forEach { if (tokens.size < length - 1) tokens += it }
            }
            tokens += sepId
            return LongArray(length) { index -> (tokens.getOrNull(index) ?: padId).toLong() }
        }

        private fun required(token: String): Int =
            vocabulary[token] ?: throw IllegalStateException("Embedding vocabulary is missing $token.")
    }

    companion object {
        const val MODEL_NAME = "all-MiniLM-L6-v2 (quantized)"
        const val MODEL_BYTES = 23L * 1024L * 1024L
        private const val MODEL_URL = "https://huggingface.co/Arhenniuss/all-MiniLM-L6-v2/resolve/main/onnx/model_quantized.onnx"
        private const val VOCAB_URL = "https://huggingface.co/Arhenniuss/all-MiniLM-L6-v2/resolve/main/vocab.txt"
        private const val MODEL_SHA256 = "afdb6f1a0e45b715d0bb9b11772f032c399babd23bfc31fed1c170afc848bdb1"
        private const val MAX_TOKENS = 256
        private val TOKEN_PATTERN = Regex("[\\p{L}\\p{N}]+|[^\\s\\p{L}\\p{N}]")

        @JvmStatic fun directLongBuffer(values: LongArray): LongBuffer {
            val bytes = ByteBuffer.allocateDirect(values.size * Long.SIZE_BYTES).order(ByteOrder.nativeOrder())
            return bytes.asLongBuffer().apply { put(values); rewind() }
        }

        private fun extractVector(value: Any?, mask: LongArray): FloatArray = when (value) {
            is Array<*> -> {
                val first = value.firstOrNull()
                when (first) {
                    is FloatArray -> first.clone()
                    is Array<*> -> {
                        val rows = first.filterIsInstance<FloatArray>()
                        require(rows.isNotEmpty()) { "Empty token embeddings." }
                        val dimensions = rows.first().size
                        val pooled = FloatArray(dimensions)
                        var count = 0
                        for (index in 0 until minOf(rows.size, mask.size)) {
                            if (mask[index] == 0L) continue
                            for (dimension in 0 until dimensions) pooled[dimension] += rows[index][dimension]
                            count++
                        }
                        require(count > 0) { "No tokens were embedded." }
                        for (dimension in pooled.indices) pooled[dimension] /= count
                        pooled
                    }
                    else -> throw IllegalStateException("Unsupported embedding model output.")
                }
            }
            else -> throw IllegalStateException("Unsupported embedding model output.")
        }

        private fun normalize(vector: FloatArray) {
            var norm = 0.0
            vector.forEach { norm += it * it }
            norm = kotlin.math.sqrt(norm)
            require(norm > 0.0) { "Embedding model returned a zero vector." }
            for (index in vector.indices) vector[index] = (vector[index] / norm).toFloat()
        }

        private fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it.toInt() and 0xff) }
        }
    }
}
