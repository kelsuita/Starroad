package com.kelsuita.starroad.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import java.io.File
import java.io.RandomAccessFile
import top.yukonga.miuix.kmp.theme.TextStyles

/**
 * Manages user-imported custom TTF/OTF fonts and OpenType `fvar` `wght` axis detection,
 * mirroring Starswish's font pipeline.
 */
object CustomFontManager {
    private const val MAX_FONT_BYTES = 128L * 1024L * 1024L
    private const val MIN_FONT_BYTES = 4096L

    private val lock = Any()
    private var cachedKey: String? = null
    private var cachedFamily: FontFamily? = null

    private val standardWeights = listOf(
        FontWeight.Normal,
        FontWeight.Medium,
        FontWeight.SemiBold,
        FontWeight.Bold,
    )

    fun fontDir(context: Context): File = File(context.filesDir, "fonts").apply { mkdirs() }

    fun customFontFile(context: Context): File = File(fontDir(context), "custom-font")

    fun hasCustomFont(context: Context): Boolean {
        val file = customFontFile(context)
        return file.isFile && file.length() >= MIN_FONT_BYTES
    }

    fun clearCache() {
        synchronized(lock) {
            cachedKey = null
            cachedFamily = null
        }
    }

    sealed interface ImportResult {
        data class Success(val displayName: String, val weightRange: IntRange?) : ImportResult
        data object TooLarge : ImportResult
        data object Invalid : ImportResult
    }

    fun importFromUri(context: Context, uri: Uri): ImportResult {
        val resolver = context.contentResolver
        val displayName = resolveDisplayName(context, uri)
        val tmp = File(fontDir(context), "custom-font.tmp")
        try {
            var copied = 0L
            resolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        copied += read
                        if (copied > MAX_FONT_BYTES) {
                            tmp.delete()
                            return ImportResult.TooLarge
                        }
                        out.write(buf, 0, read)
                    }
                }
            } ?: return ImportResult.Invalid

            if (copied < MIN_FONT_BYTES) {
                tmp.delete()
                return ImportResult.Invalid
            }

            // Verify Android can parse this typeface before promoting it.
            val parsed = runCatching { Typeface.createFromFile(tmp) }.getOrNull()
            if (parsed == null) {
                tmp.delete()
                return ImportResult.Invalid
            }

            val target = customFontFile(context)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            clearCache()
            return ImportResult.Success(displayName, detectWeightRange(target))
        } catch (_: Throwable) {
            tmp.delete()
            return ImportResult.Invalid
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

    /**
     * Parses the OpenType `fvar` table for a `wght` variation axis (min..max),
     * returning null if the font is static or cannot be parsed.
     */
    fun detectWeightRange(file: File): IntRange? {
        if (!file.isFile || file.length() < 64L) return null
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val sfnt = raf.readInt()
                // TrueType (0x00010000), OpenType CFF ('OTTO'), or Apple 'true'
                if (sfnt != 0x00010000 && sfnt != 0x4F54544F && sfnt != 0x74727565) return@use null
                val numTables = raf.readUnsignedShort()
                raf.skipBytes(6)
                var fvarOffset = -1L
                for (i in 0 until numTables) {
                    val tag = raf.readInt()
                    raf.skipBytes(4) // checksum
                    val offset = raf.readInt().toLong() and 0xFFFFFFFFL
                    raf.skipBytes(4) // length
                    if (tag == 0x66766172) { // 'fvar'
                        fvarOffset = offset
                        break
                    }
                }
                if (fvarOffset < 0L) return@use null
                raf.seek(fvarOffset)
                val major = raf.readUnsignedShort()
                raf.skipBytes(2) // minor
                if (major != 1) return@use null
                val axesOffset = raf.readUnsignedShort()
                raf.skipBytes(2) // reserved
                val axisCount = raf.readUnsignedShort()
                val axisSize = raf.readUnsignedShort()
                if (axisSize < 20) return@use null
                for (a in 0 until axisCount) {
                    raf.seek(fvarOffset + axesOffset + a.toLong() * axisSize)
                    val axisTag = raf.readInt()
                    if (axisTag == 0x77676874) { // 'wght'
                        val minFixed = raf.readInt()
                        raf.skipBytes(4) // default
                        val maxFixed = raf.readInt()
                        val minW = (minFixed / 65536.0).toInt().coerceIn(100, 900)
                        val maxW = (maxFixed / 65536.0).toInt().coerceIn(100, 900)
                        if (maxW > minW) return@use minW..maxW
                    }
                }
                null
            }
        }.getOrNull()
    }

    @OptIn(ExperimentalTextApi::class)
    fun loadFontFamily(context: Context, appearance: Appearance): FontFamily? {
        if (appearance.fontMode != 1) return null
        val file = customFontFile(context)
        if (!file.isFile || file.length() < MIN_FONT_BYTES) return null
        val weight = appearance.fontWeight.coerceIn(100, 900)
        val key = "${file.lastModified()}_${file.length()}_${weight}_${appearance.fontRevision}"
        synchronized(lock) {
            if (key == cachedKey) return cachedFamily
        }
        val family = runCatching {
            val range = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) detectWeightRange(file) else null
            if (range != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val scale = if (weight < 400) weight / 400f else 1f
                val fonts = standardWeights.map { target ->
                    val mapped = mapWeight(target.weight, weight, range.last, scale).coerceIn(range.first, range.last)
                    Font(
                        file = file,
                        weight = target,
                        variationSettings = FontVariation.Settings(FontVariation.weight(mapped)),
                    )
                }
                FontFamily(fonts)
            } else {
                FontFamily(Font(file = file, weight = FontWeight(weight)))
            }
        }.getOrNull()
        synchronized(lock) {
            cachedKey = key
            cachedFamily = family
        }
        return family
    }

    private fun mapWeight(roleWeight: Int, baseWeight: Int, maxWeight: Int, thinScale: Float): Int {
        val delta = roleWeight - 400
        return if (delta <= 0) {
            baseWeight
        } else {
            val scaled = baseWeight + (delta * thinScale).toInt()
            scaled.coerceAtMost(maxWeight)
        }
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

    fun weightLabelKey(weight: Int): String {
        val bucket = (((weight.coerceIn(100, 900) + 50) / 100) * 100).coerceIn(100, 900)
        return "theme.font_weight_$bucket"
    }
}
