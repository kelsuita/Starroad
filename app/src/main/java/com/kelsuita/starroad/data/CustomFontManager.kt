package com.kelsuita.starroad.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.TextStyles

/**
 * Manages app font choices aligned with Starswish:
 * - [FOLLOW_SYSTEM]: keep the system font.
 * - [DOWNLOADED_SERIF]: Dream Han Serif Full VF (~60 MB variable font downloaded on demand).
 * - [CUSTOM]: a user-picked TTF/OTF copied into app-private storage.
 */
object CustomFontManager {
    const val FOLLOW_SYSTEM = 0
    const val DOWNLOADED_SERIF = 1
    const val CUSTOM = 2

    const val DEFAULT_WEIGHT = 400
    const val MIN_WEIGHT = 100
    const val MAX_WEIGHT = 900

    val SERIF_WEIGHT_RANGE = 250..900

    const val SERIF_FILE_NAME = "dream-han-serif-vf.ttf"
    const val CUSTOM_FILE_NAME = "custom-font"
    const val SERIF_DOWNLOAD_MB = 60
    private const val SERIF_BYTES = 62_516_540L

    private const val MIN_CUSTOM_BYTES = 16L * 1024L
    private const val MAX_CUSTOM_BYTES = 128L * 1024L * 1024L

    internal const val GiteeSerifUrl =
        "https://gitee.com/kelsuita/dream-han-serif-vf/releases/download/v1.1.0/v1.1.0_DreamHanSerifFullVF.ttf"
    internal const val GitHubSerifUrl =
        "https://github.com/kelsuita/dream-han-serif-vf/releases/download/v1.1.0/DreamHanSerifFullVF.ttf"

    private val UiWeights = listOf(
        FontWeight.Normal,
        FontWeight.Medium,
        FontWeight.Bold,
        FontWeight.Black,
    )

    data class WeightInstance(val weight: Int, val name: String?)

    private data class RawWeightInstance(val weight: Int, val nameId: Int)
    private data class NameRecord(val platform: Int, val language: Int, val text: String)
    private data class WeightInfo(
        val range: IntRange?,
        val instances: List<RawWeightInstance>,
        val names: Map<Int, List<NameRecord>>,
    )

    class FontTooLarge : IOException("font file too large")

    private val CacheLock = Any()

    private var cachedInfoFile: File? = null
    private var cachedInfoStamp = Long.MIN_VALUE
    private var cachedInfo: WeightInfo? = null

    private var cachedChoice = -1
    private var cachedWeight = DEFAULT_WEIGHT
    private var cachedStamp = Long.MIN_VALUE
    private var cachedFamily: FontFamily? = null

    fun normalizeWeight(weight: Int): Int = weight.coerceIn(MIN_WEIGHT, MAX_WEIGHT)

    internal fun serifUrls(language: AppLanguage): List<String> =
        if (language == AppLanguage.SimplifiedChinese) {
            listOf(GiteeSerifUrl, GitHubSerifUrl)
        } else {
            listOf(GitHubSerifUrl, GiteeSerifUrl)
        }

    fun fontDir(context: Context): File = File(context.filesDir, "fonts").apply { mkdirs() }

    fun customFontFile(context: Context): File = File(fontDir(context), CUSTOM_FILE_NAME)

    fun serifFile(context: Context): File = File(fontDir(context), SERIF_FILE_NAME)

    fun hasCustomFont(context: Context): Boolean = isUsableCustom(customFontFile(context))

    fun serifDownloaded(context: Context): Boolean = isUsableSerif(serifFile(context))

    fun serifDownloadMb(context: Context): Int = if (serifDownloaded(context)) 0 else SERIF_DOWNLOAD_MB

    private fun isUsableSerif(file: File): Boolean = file.isFile && file.length() == SERIF_BYTES

    private fun isUsableCustom(file: File): Boolean = file.isFile && file.length() >= MIN_CUSTOM_BYTES

    fun clearPartials(context: Context) {
        fontDir(context).listFiles { file -> file.name.endsWith(".part") }?.forEach { it.delete() }
    }

    fun clearCache() {
        synchronized(CacheLock) {
            cachedChoice = -1
            cachedFamily = null
            cachedInfoFile = null
            cachedInfoStamp = Long.MIN_VALUE
            cachedInfo = null
        }
    }

    fun repairSerif(context: Context) {
        val file = serifFile(context)
        if (!isUsableSerif(file)) return
        runCatching {
            if (repairLocaFormat(file)) {
                Log.i("CustomFontManager", "repaired serif loca format")
                clearCache()
            }
        }.onFailure { error ->
            Log.w("CustomFontManager", "cannot repair serif headers", error)
        }
    }

    internal fun repairLocaFormat(file: File): Boolean {
        if (!file.isFile || file.length() < 12) return false
        RandomAccessFile(file, "rw").use { font ->
            val magic = font.readInt()
            if (magic != 0x00010000 && magic != 0x4F54544F && magic != 0x74727565) return false
            val tableCount = font.readUnsignedShort()
            if (tableCount == 0) return false
            font.seek(12)
            var headOffset = -1L
            var headLength = 0L
            var maxpOffset = -1L
            var maxpLength = 0L
            var locaLength = -1L
            repeat(tableCount) {
                val tag = font.readInt()
                font.readInt()
                val offset = font.readInt().toLong() and 0xFFFF_FFFFL
                val length = font.readInt().toLong() and 0xFFFF_FFFFL
                when (tag) {
                    0x68656164 -> { headOffset = offset; headLength = length } // head
                    0x6D617870 -> { maxpOffset = offset; maxpLength = length } // maxp
                    0x6C6F6361 -> locaLength = length // loca
                }
            }
            val size = file.length()
            if (headOffset < 0 || maxpOffset < 0 || locaLength < 0) return false
            if (headLength < 54 || maxpLength < 6) return false
            if (headOffset + headLength > size || maxpOffset + maxpLength > size) return false
            font.seek(headOffset + 50)
            val locaFormat = font.readUnsignedShort()
            font.seek(maxpOffset + 4)
            val glyphCount = font.readUnsignedShort()
            if (locaFormat != 0 || locaLength != (glyphCount + 1L) * 4L) return false
            font.seek(headOffset + 50)
            font.writeShort(1)
            return true
        }
    }

    fun deleteSerif(context: Context) {
        val file = serifFile(context)
        file.delete()
        File(file.parentFile, file.name + ".part").delete()
        clearCache()
    }

    private fun readWeightInfo(file: File): WeightInfo? = runCatching {
        if (!file.isFile || file.length() < 12) return@runCatching null
        RandomAccessFile(file, "r").use { raf ->
            fun u16(at: Long): Int {
                raf.seek(at)
                return (raf.read() shl 8) or raf.read()
            }
            fun u32(at: Long): Long {
                raf.seek(at)
                return (u16(at).toLong() shl 16) or u16(at + 2).toLong()
            }
            fun fixed(at: Long): Float = u32(at).toInt() / 65536f
            fun tag(at: Long): String {
                raf.seek(at)
                return ByteArray(4).also { raf.readFully(it) }.toString(Charsets.US_ASCII)
            }
            val tableCount = u16(4)
            var fvar = -1L
            var name = -1L
            for (i in 0 until tableCount) {
                val entry = 12L + i * 16
                when (tag(entry)) {
                    "fvar" -> fvar = u32(entry + 8)
                    "name" -> name = u32(entry + 8)
                }
            }
            if (fvar < 0) return@use WeightInfo(null, emptyList(), emptyMap())
            val axesOffset = u16(fvar + 4).toLong()
            val axisCount = u16(fvar + 8)
            val axisSize = u16(fvar + 10)
            var wghtIndex = -1
            var wghtMin = 0f
            var wghtMax = 0f
            for (i in 0 until axisCount) {
                val axis = fvar + axesOffset + i.toLong() * axisSize
                if (tag(axis) != "wght") continue
                wghtIndex = i
                wghtMin = fixed(axis + 4)
                wghtMax = fixed(axis + 12)
            }
            if (wghtIndex < 0) return@use WeightInfo(null, emptyList(), emptyMap())
            val range = continuousWeightRange(wghtMin, wghtMax)
            val instanceCount = u16(fvar + 12)
            val instanceSize = u16(fvar + 14)
            val instancesStart = fvar + axesOffset + axisCount.toLong() * axisSize
            val instances = mutableListOf<RawWeightInstance>()
            if (instanceCount > 0 && instanceSize >= 4 + axisCount * 4) {
                for (i in 0 until instanceCount) {
                    val instance = instancesStart + i.toLong() * instanceSize
                    val weight = fixed(instance + 4 + wghtIndex * 4L).roundToInt()
                    instances += RawWeightInstance(weight, u16(instance))
                }
            }
            WeightInfo(range, instances, readNameRecords(raf, name, instances.mapTo(mutableSetOf()) { it.nameId }))
        }
    }.getOrNull()

    private fun readNameRecords(
        raf: RandomAccessFile,
        table: Long,
        ids: Set<Int>,
    ): Map<Int, List<NameRecord>> = runCatching {
        if (table < 0 || ids.isEmpty()) return@runCatching emptyMap()
        fun u16(at: Long): Int {
            raf.seek(at)
            return (raf.read() shl 8) or raf.read()
        }
        val count = u16(table + 2)
        val storage = table + u16(table + 4)
        val names = mutableMapOf<Int, MutableList<NameRecord>>()
        for (i in 0 until count) {
            val record = table + 6 + i * 12L
            val platform = u16(record)
            val language = u16(record + 4)
            val nameId = u16(record + 6)
            if (nameId !in ids) continue
            val length = u16(record + 8)
            val offset = u16(record + 10)
            if (length <= 0) continue
            val bytes = ByteArray(length)
            raf.seek(storage + offset)
            raf.readFully(bytes)
            val text = when (platform) {
                0, 3 -> bytes.toString(Charsets.UTF_16BE)
                1 -> bytes.toString(Charsets.ISO_8859_1)
                else -> null
            }?.trim('\u0000', ' ', '\n', '\r')
            if (!text.isNullOrEmpty()) {
                names.getOrPut(nameId) { mutableListOf() } += NameRecord(platform, language, text)
            }
        }
        names
    }.getOrDefault(emptyMap())

    private fun selectName(records: List<NameRecord>, pack: String): String? {
        if (records.isEmpty()) return null
        val language = pack.lowercase(Locale.ROOT)
        return records.minByOrNull { nameScore(it, language) }?.text
    }

    private fun nameScore(record: NameRecord, pack: String): Int {
        val mac = record.platform == 1
        val (exact, generic) = when {
            pack.startsWith("zh-cn") || pack.startsWith("zh-hans") ->
                if (mac) 33 to 33 else 0x0804 to 0x0004
            pack.startsWith("zh-tw") || pack.startsWith("zh-hk") || pack.startsWith("zh-hant") ->
                if (mac) 19 to 19 else 0x0404 to 0x0004
            pack.startsWith("ja") -> if (mac) 11 to 11 else 0x0411 to 0x0011
            else -> if (mac) 0 to 0 else 0x0409 to 0x0009
        }
        val english = if (mac) 0 else 0x0409
        val languageScore = when (record.language) {
            exact -> 0
            generic -> 1
            english -> 2
            else -> 3
        }
        val platformScore = when (record.platform) {
            3 -> 0
            0 -> 2
            1 -> 4
            else -> 6
        }
        return languageScore * 10 + platformScore
    }

    internal fun continuousWeightRange(min: Float, max: Float): IntRange? {
        if (!min.isFinite() || !max.isFinite()) return null
        val start = ceil(min).toInt().coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        val end = floor(max).toInt().coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        return if (start < end) start..end else null
    }

    private fun weightInfo(file: File): WeightInfo? = synchronized(CacheLock) {
        if (!file.isFile) return@synchronized null
        val stamp = file.length() xor file.lastModified()
        if (file == cachedInfoFile && stamp == cachedInfoStamp) return@synchronized cachedInfo
        val info = readWeightInfo(file)
        cachedInfoFile = file
        cachedInfoStamp = stamp
        cachedInfo = info
        info
    }

    fun customWeightRange(file: File): IntRange? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) weightInfo(file)?.range else null

    fun customWeightInstances(file: File): List<WeightInstance> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()
        val info = weightInfo(file) ?: return emptyList()
        val range = info.range ?: return emptyList()
        val pack = Languages.current.pack.ifEmpty { "en" }
        return info.instances
            .filter { it.weight in range }
            .sortedBy { it.weight }
            .map { WeightInstance(it.weight, info.names[it.nameId]?.let { names -> selectName(names, pack) }) }
            .distinctBy { it.weight }
    }

    fun weightInstanceName(instances: List<WeightInstance>, weight: Int): String? {
        if (instances.isEmpty()) return null
        val ordered = instances.sortedBy { it.weight }
        val chosen = ordered.lastOrNull { it.weight <= weight && !it.name.isNullOrBlank() }
            ?: ordered.firstOrNull { !it.name.isNullOrBlank() }
            ?: ordered.lastOrNull { it.weight <= weight }
            ?: ordered.first()
        return chosen.name
    }

    fun weightRange(context: Context, choice: Int): IntRange? = when (choice) {
        DOWNLOADED_SERIF -> if (serifDownloaded(context)) {
            customWeightRange(serifFile(context)) ?: SERIF_WEIGHT_RANGE
        } else {
            SERIF_WEIGHT_RANGE
        }
        CUSTOM -> customWeightRange(customFontFile(context))
        else -> null
    }

    fun nearestStandardWeight(weight: Int): Int {
        val clamped = weight.coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        return ((clamped + 50) / 100 * 100).coerceIn(MIN_WEIGHT, MAX_WEIGHT)
    }

    fun isSingleWeight(file: File): Boolean = customWeightRange(file) == null

    fun lacksUiWeights(file: File, baseWeight: Int = DEFAULT_WEIGHT): Boolean {
        val range = customWeightRange(file) ?: return true
        val availableMax = range.last
        return UiWeights.any {
            shiftedWeight(it.weight, baseWeight, availableMax, ladderScale(baseWeight)) !in range
        }
    }

    private fun shiftedWeight(
        weight: Int,
        baseWeight: Int,
        availableMax: Int = MAX_WEIGHT,
        scale: Float = 1f,
    ): Int {
        val offset = if (weight == FontWeight.Black.weight) {
            (availableMax - DEFAULT_WEIGHT).coerceIn(300, 500)
        } else {
            weight - DEFAULT_WEIGHT
        }
        return (baseWeight + (offset * scale).roundToInt()).coerceIn(MIN_WEIGHT, MAX_WEIGHT)
    }

    private fun ladderScale(baseWeight: Int): Float =
        if (baseWeight < DEFAULT_WEIGHT) baseWeight.toFloat() / DEFAULT_WEIGHT else 1f

    @OptIn(ExperimentalTextApi::class)
    private fun customFamily(file: File, baseWeight: Int): FontFamily {
        val range = customWeightRange(file)
        if (range != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return FontFamily(
                UiWeights.map { weight ->
                    val target = shiftedWeight(
                        weight.weight,
                        baseWeight,
                        range.last,
                        ladderScale(baseWeight),
                    ).coerceIn(range.first, range.last)
                    Font(
                        file = file,
                        weight = weight,
                        variationSettings = FontVariation.Settings(FontVariation.weight(target)),
                    )
                },
            )
        }
        return FontFamily(Font(file = file, weight = FontWeight(baseWeight.coerceIn(MIN_WEIGHT, MAX_WEIGHT))))
    }

    fun load(context: Context, choice: Int, baseWeight: Int = DEFAULT_WEIGHT): FontFamily? {
        val weight = when (choice) {
            DOWNLOADED_SERIF -> baseWeight.coerceIn(SERIF_WEIGHT_RANGE)
            CUSTOM -> customWeightRange(customFontFile(context))?.let { baseWeight.coerceIn(it) }
                ?: DEFAULT_WEIGHT
            else -> return null
        }
        val file = when (choice) {
            DOWNLOADED_SERIF -> serifFile(context)
            CUSTOM -> customFontFile(context)
            else -> return null
        }
        val stamp = file.length() xor file.lastModified()
        synchronized(CacheLock) {
            if (choice == cachedChoice && weight == cachedWeight && stamp == cachedStamp) return cachedFamily
            val family = runCatching {
                when (choice) {
                    DOWNLOADED_SERIF -> if (isUsableSerif(file)) customFamily(file, weight) else null
                    CUSTOM -> if (isUsableCustom(file)) customFamily(file, weight) else null
                    else -> null
                }
            }.getOrNull()
            cachedChoice = choice
            cachedWeight = weight
            cachedStamp = stamp
            cachedFamily = family
            return family
        }
    }

    suspend fun downloadSerif(context: Context, onProgress: (Float) -> Unit) {
        withContext(Dispatchers.IO) {
            val target = serifFile(context)
            if (isUsableSerif(target)) return@withContext
            val urls = serifUrls(Languages.current)
            val report: suspend (Float) -> Unit = { value ->
                withContext(Dispatchers.Main) { onProgress(value) }
            }
            var lastPercent = -1
            downloadFile(
                urls = urls,
                target = target,
                onAttempt = {
                    lastPercent = -1
                    report(0f)
                },
            ) { fraction ->
                val percent = (fraction * 100).toInt()
                if (percent != lastPercent) {
                    lastPercent = percent
                    report(fraction)
                }
            }
            clearCache()
        }
    }

    suspend fun importCustom(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri)
        val temp = File(fontDir(context), "custom-font.part")
        temp.delete()
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IOException("no stream for $uri")
            input.use { source ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    while (true) {
                        ensureActive()
                        val read = source.read(buffer)
                        if (read < 0) break
                        written += read
                        if (written > MAX_CUSTOM_BYTES) throw FontTooLarge()
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (temp.length() < MIN_CUSTOM_BYTES) throw IOException("font file too small")
            Typeface.createFromFile(temp)
            val target = customFontFile(context)
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
            }
            clearCache()
            displayName
        } finally {
            temp.delete()
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        val queried = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx).orEmpty().trim() else ""
                } else {
                    ""
                }
            }
        }.getOrNull().orEmpty()
        if (queried.isNotEmpty()) return queried
        return uri.lastPathSegment?.substringAfterLast('/')?.trim().orEmpty()
    }

    private suspend fun downloadFile(
        urls: List<String>,
        target: File,
        onAttempt: suspend () -> Unit,
        onProgress: suspend (Float) -> Unit,
    ) {
        val temp = File(target.parentFile, target.name + ".part")
        var last: IOException? = null
        for (url in urls) {
            try {
                temp.delete()
                onAttempt()
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Starroad")
                }
                try {
                    if (connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode}")
                    val total = connection.contentLengthLong
                    connection.inputStream.use { input ->
                        temp.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var written = 0L
                            while (true) {
                                coroutineContext.ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                written += read
                                if (total > 0) onProgress((written.toFloat() / total).coerceIn(0f, 1f))
                            }
                            if (written != SERIF_BYTES) throw IOException("short font file")
                            if (total > 0 && written < total) throw IOException("truncated font file")
                        }
                    }
                } finally {
                    connection.disconnect()
                }
                repairLocaFormat(temp)
                Typeface.createFromFile(temp)
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                return
            } catch (error: IOException) {
                Log.w("CustomFontManager", "serif download failed via $url", error)
                last = error
                temp.delete()
            } catch (error: RuntimeException) {
                Log.w("CustomFontManager", "serif payload invalid via $url", error)
                last = IOException("invalid font file", error)
                temp.delete()
            }
        }
        throw last ?: IOException("download failed")
    }

    fun applyFontFamily(base: TextStyles, fontFamily: FontFamily): TextStyles = TextStyles(
        main = base.main.copy(fontFamily = fontFamily),
        paragraph = base.paragraph.copy(fontFamily = fontFamily),
        body1 = base.body1.copy(fontFamily = fontFamily),
        body2 = base.body2.copy(fontFamily = fontFamily),
        button = base.button.copy(fontFamily = fontFamily),
        footnote1 = base.footnote1.copy(fontFamily = fontFamily),
        footnote2 = base.footnote2.copy(fontFamily = fontFamily),
        headline1 = base.headline1.copy(fontFamily = fontFamily),
        headline2 = base.headline2.copy(fontFamily = fontFamily),
        subtitle = base.subtitle.copy(fontFamily = fontFamily),
        title1 = base.title1.copy(fontFamily = fontFamily),
        title2 = base.title2.copy(fontFamily = fontFamily),
        title3 = base.title3.copy(fontFamily = fontFamily),
        title4 = base.title4.copy(fontFamily = fontFamily),
    )

    fun weightLabelKey(weight: Int): String = "theme.font_weight_${nearestStandardWeight(weight)}"
}
