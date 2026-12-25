package com.kelsuita.starroad.auto.vector

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.nio.LongBuffer
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal class BgeTokenizer(ctx: Context) {
    private val vocab = HashMap<String, Int>(24000)
    private var idUnk = 100
    private var idCls = 101
    private var idSep = 102
    var isLoaded: Boolean = false
        private set

    init {
        try {
            BufferedReader(InputStreamReader(ctx.assets.open(VectorConfig.VOCAB_ASSET), Charsets.UTF_8)).use { br ->
                var idx = 0
                while (true) {
                    val line = br.readLine() ?: break
                    vocab[line.trim()] = idx++
                }
            }
            vocab["[UNK]"]?.let { idUnk = it }
            vocab["[CLS]"]?.let { idCls = it }
            vocab["[SEP]"]?.let { idSep = it }
            isLoaded = vocab.isNotEmpty()
        } catch (_: Throwable) {
            isLoaded = false
        }
    }

    data class Encoding(val inputIds: LongArray, val attentionMask: LongArray, val tokenTypeIds: LongArray)

    fun encode(text: String, maxLen: Int = 128): Encoding {
        val ids = ArrayList<Int>(32)
        ids.add(idCls)
        if (text.isNotEmpty()) {
            for (word in basicTokenize(text)) {
                for (id in wordPiece(word)) {
                    if (ids.size >= maxLen - 1) break
                    ids.add(id)
                }
                if (ids.size >= maxLen - 1) break
            }
        }
        ids.add(idSep)
        val n = ids.size
        return Encoding(
            inputIds = LongArray(n) { ids[it].toLong() },
            attentionMask = LongArray(n) { 1L },
            tokenTypeIds = LongArray(n) { 0L },
        )
    }

    private fun basicTokenize(text: String): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val charCount = Character.charCount(cp)
            when {
                Character.isWhitespace(cp) -> {
                    if (cur.isNotEmpty()) { out.add(cur.toString()); cur.setLength(0) }
                }
                isCjk(cp) || isPunct(cp) -> {
                    if (cur.isNotEmpty()) { out.add(cur.toString()); cur.setLength(0) }
                    out.add(String(Character.toChars(cp)).lowercase(Locale.ROOT))
                }
                else -> cur.appendCodePoint(Character.toLowerCase(cp))
            }
            i += charCount
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    private fun wordPiece(token: String): List<Int> {
        if (token.length > 100) return listOf(idUnk)
        vocab[token]?.let { return listOf(it) }
        val out = ArrayList<Int>()
        var start = 0
        while (start < token.length) {
            var end = token.length
            var foundId: Int? = null
            while (start < end) {
                val sub = if (start > 0) "##${token.substring(start, end)}" else token.substring(start, end)
                val id = vocab[sub]
                if (id != null) {
                    foundId = id
                    break
                }
                end--
            }
            if (foundId == null) return listOf(idUnk)
            out.add(foundId)
            start = end
        }
        return out
    }

    private fun isCjk(cp: Int): Boolean =
        (cp in 0x4E00..0x9FFF) || (cp in 0x3400..0x4DBF) || (cp in 0xF900..0xFAFF)

    private fun isPunct(cp: Int): Boolean {
        val type = Character.getType(cp)
        return type == Character.CONNECTOR_PUNCTUATION.toInt() ||
            type == Character.DASH_PUNCTUATION.toInt() ||
            type == Character.START_PUNCTUATION.toInt() ||
            type == Character.END_PUNCTUATION.toInt() ||
            type == Character.OTHER_PUNCTUATION.toInt() ||
            type == Character.MATH_SYMBOL.toInt() ||
            type == Character.CURRENCY_SYMBOL.toInt()
    }
}

class BgeEmbedder private constructor(private val appContext: Context) {
    private var tokenizer: BgeTokenizer? = null
    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null

    @Volatile
    var isReady: Boolean = false
        private set

    private val exec = Executors.newSingleThreadExecutor { r ->
        Thread(r, "bge-embed").apply { isDaemon = true }
    }

    fun warmUpAsync() {
        if (isReady) return
        try {
            exec.execute { ensureLoaded() }
        } catch (_: Throwable) {
        }
    }

    fun embedWithTimeout(text: String, timeoutMs: Long): FloatArray? {
        if (Thread.currentThread().name.startsWith("bge-embed")) return embedSync(text)
        val latch = CountDownLatch(1)
        val holder = arrayOfNulls<FloatArray>(1)
        try {
            exec.execute {
                try {
                    holder[0] = embedSync(text)
                } finally {
                    latch.countDown()
                }
            }
        } catch (_: Throwable) {
            return null
        }
        return try {
            if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS)) null else holder[0]
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        }
    }

    @Synchronized
    fun ensureLoaded(): Boolean {
        if (isReady) return true
        return try {
            val tok = tokenizer ?: BgeTokenizer(appContext).also { tokenizer = it }
            if (!tok.isLoaded) return false
            val modelFile = prepareModelFile()
            val e = OrtEnvironment.getEnvironment().also { env = it }
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(maxOf(1, minOf(2, Runtime.getRuntime().availableProcessors() / 2)))
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            session = e.createSession(modelFile.absolutePath, opts)
            isReady = true
            VectorConfig.setModelReady(appContext, true)
            true
        } catch (t: Throwable) {
            isReady = false
            VectorConfig.setModelReady(appContext, false)
            false
        }
    }

    private fun prepareModelFile(): File {
        val dir = File(appContext.filesDir, "vector").apply { if (!exists()) mkdirs() }
        val out = File(dir, "bge-small-zh-v1.5-int8.onnx")
        val assetLen = runCatching { appContext.assets.openFd(VectorConfig.MODEL_ASSET).use { it.length } }.getOrDefault(-1L)
        if (out.exists() && assetLen > 0L && out.length() == assetLen) return out
        appContext.assets.open(VectorConfig.MODEL_ASSET).use { input ->
            FileOutputStream(out).use { output ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    output.write(buf, 0, n)
                }
                output.flush()
            }
        }
        return out
    }

    @Synchronized
    fun embedSync(text: String): FloatArray? {
        if (!isReady && !ensureLoaded()) return null
        val tok = tokenizer ?: return null
        val e = env ?: return null
        val s = session ?: return null
        return try {
            val enc = tok.encode(text)
            val shape = longArrayOf(1L, enc.inputIds.size.toLong())
            OnnxTensor.createTensor(e, LongBuffer.wrap(enc.inputIds), shape).use { ids ->
                OnnxTensor.createTensor(e, LongBuffer.wrap(enc.attentionMask), shape).use { mask ->
                    OnnxTensor.createTensor(e, LongBuffer.wrap(enc.tokenTypeIds), shape).use { types ->
                        val inputs = HashMap<String, OnnxTensor>(3)
                        for (name in s.inputNames) {
                            when {
                                name.contains("input_ids") -> inputs[name] = ids
                                name.contains("attention_mask") -> inputs[name] = mask
                                name.contains("token_type") -> inputs[name] = types
                            }
                        }
                        s.run(inputs).use { result ->
                            val raw = result[0].value
                            val clsVec: FloatArray = when (raw) {
                                is Array<*> -> {
                                    val first = raw[0]
                                    when (first) {
                                        is Array<*> -> first[0] as FloatArray
                                        is FloatArray -> first
                                        else -> return null
                                    }
                                }
                                else -> return null
                            }
                            VectorCodec.l2Normalize(clsVec.copyOf())
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            null
        }
    }

    companion object {
        @Volatile
        private var instance: BgeEmbedder? = null

        fun get(context: Context): BgeEmbedder =
            instance ?: synchronized(this) {
                instance ?: BgeEmbedder(context.applicationContext).also { instance = it }
            }
    }
}
