package com.kelsuita.starroad.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class ResolvedLocation(
    val latitude: Double,
    val longitude: Double,
    val address: String,
)

@Serializable
data class SavedFilterPreset(
    val id: String,
    val name: String,
    val detailTypes: Set<Int> = emptySet(),
    val accountIds: Set<Long> = emptySet(),
    val smallTypeIds: Set<Long> = emptySet(),
    val tagIds: Set<Long> = emptySet(),
    val shopIds: Set<Long> = emptySet(),
    val onlyRefunds: Boolean = false,
)

object DetailMediaAndFilterStore {
    private const val PREFS = "starroad_saved_filters_prefs"
    private const val KEY_FILTERS = "saved_filter_presets_json"
    private val json = Json { ignoreUnknownKeys = true }

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadFilterPresets(ctx: Context): List<SavedFilterPreset> {
        val raw = prefs(ctx).getString(KEY_FILTERS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<SavedFilterPreset>>(raw) }.getOrDefault(emptyList())
    }

    fun saveFilterPreset(ctx: Context, preset: SavedFilterPreset): List<SavedFilterPreset> {
        val next = loadFilterPresets(ctx).filterNot { it.id == preset.id } + preset
        prefs(ctx).edit { putString(KEY_FILTERS, json.encodeToString(next)) }
        return next
    }

    fun deleteFilterPreset(ctx: Context, id: String): List<SavedFilterPreset> {
        val next = loadFilterPresets(ctx).filterNot { it.id == id }
        prefs(ctx).edit { putString(KEY_FILTERS, json.encodeToString(next)) }
        return next
    }

    fun exportRaw(ctx: Context): String? = prefs(ctx).getString(KEY_FILTERS, null)

    fun importRaw(ctx: Context, raw: String?) {
        prefs(ctx).edit {
            if (raw.isNullOrBlank()) remove(KEY_FILTERS) else putString(KEY_FILTERS, raw)
        }
    }

    fun clearFilterPresets(ctx: Context) {
        prefs(ctx).edit { remove(KEY_FILTERS) }
    }

    /**
     * Copies and compresses a picked bill photo into app-private `filesDir/bill_images/`.
     * @param qualityMode 0 = standard (1280px, 80%), 1 = high (1920px, 88%), 2 = original (2560px, 95%)
     */
    suspend fun copyAndCompressBillImage(
        context: Context,
        uri: Uri,
        qualityMode: Int = 0,
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val maxDim = when (qualityMode) {
                2 -> 2560
                1 -> 1920
                else -> 1280
            }
            val jpegQuality = when (qualityMode) {
                2 -> 95
                1 -> 88
                else -> 80
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return@runCatching null

            var sample = 1
            while (maxOf(srcW / sample, srcH / sample) > maxDim * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@runCatching null

            val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height).toFloat())
            val finalBmp = if (scale < 0.99f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true,
                ).also { if (it !== decoded) decoded.recycle() }
            } else {
                decoded
            }

            val dir = File(context.filesDir, "bill_images").apply { mkdirs() }
            val suffix = java.util.UUID.randomUUID().toString().substring(0, 8)
            val fileName = "bill_${System.currentTimeMillis()}_$suffix.jpg"
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { fos ->
                finalBmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality, fos)
            }
            finalBmp.recycle()
            "bill_images/$fileName"
        }.getOrNull()
    }

    fun hasLocationPermission(context: Context): Boolean {
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    @SuppressLint("MissingPermission")
    suspend fun resolveCurrentLocation(context: Context): ResolvedLocation? = withContext(Dispatchers.IO) {
        if (!hasLocationPermission(context)) return@withContext null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@withContext null
        val providers = listOf(
            LocationManager.FUSED_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        var best: Location? = null
        for (p in providers) {
            val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) best = loc
        }
        val loc = best ?: return@withContext null
        val addressText = runCatching {
            @Suppress("DEPRECATION")
            val list = Geocoder(context, Locale.CHINA).getFromLocation(loc.latitude, loc.longitude, 1)
            val a = list?.firstOrNull()
            if (a != null) {
                listOfNotNull(a.locality, a.subLocality, a.thoroughfare, a.featureName)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString("")
                    .ifBlank { a.getAddressLine(0).orEmpty() }
            } else {
                ""
            }
        }.getOrDefault("")

        ResolvedLocation(
            latitude = loc.latitude,
            longitude = loc.longitude,
            address = addressText.ifBlank { "%.4f, %.4f".format(loc.latitude, loc.longitude) },
        )
    }
}
