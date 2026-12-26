package com.kelsuita.starroad.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Cover image crop target matching the home/accounts hero card (~2.3:1). */
internal const val COVER_CROP_WIDTH = 1200
internal const val COVER_CROP_HEIGHT = 520

/**
 * Picks a cover image and hands it to the system crop UI at [COVER_CROP_WIDTH] x
 * [COVER_CROP_HEIGHT]. If the device has no crop activity, falls back to the original image.
 */
@Composable
internal fun rememberCoverCropPicker(onCoverReady: (Uri) -> Unit): ActivityResultLauncher<String> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnCoverReady by rememberUpdatedState(onCoverReady)
    var pendingSourceStr by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingStagePath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingOutputPath by rememberSaveable { mutableStateOf<String?>(null) }

    val cropLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val source = pendingSourceStr?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val stage = pendingStagePath?.let(::File)
        val output = pendingOutputPath?.let(::File)
        pendingSourceStr = null
        pendingStagePath = null
        pendingOutputPath = null
        stage?.delete()
        when {
            result.resultCode == Activity.RESULT_OK && output != null && output.isFile && output.length() > 0L ->
                currentOnCoverReady(Uri.fromFile(output))
            result.resultCode == Activity.RESULT_OK && source != null ->
                currentOnCoverReady(source)
            else -> output?.delete()
        }
    }

    return rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { source ->
        if (source != null) {
            scope.launch {
                val pair = withContext(Dispatchers.IO) { createCoverCropFiles(context, source) }
                if (pair == null) {
                    currentOnCoverReady(source)
                } else {
                    val (stagedSource, output) = pair
                    pendingSourceStr = source.toString()
                    pendingStagePath = stagedSource.absolutePath
                    pendingOutputPath = output.absolutePath
                    val authority = "${context.packageName}.updates"
                    val sourceUri = FileProvider.getUriForFile(context, authority, stagedSource)
                    val outputUri = FileProvider.getUriForFile(context, authority, output)
                    val intent = buildCoverCropIntent(context, sourceUri, outputUri)
                    try {
                        cropLauncher.launch(intent)
                    } catch (_: ActivityNotFoundException) {
                        pendingSourceStr = null
                        pendingStagePath = null
                        pendingOutputPath = null
                        stagedSource.delete()
                        output.delete()
                        currentOnCoverReady(source)
                    } catch (_: SecurityException) {
                        pendingSourceStr = null
                        pendingStagePath = null
                        pendingOutputPath = null
                        stagedSource.delete()
                        output.delete()
                        currentOnCoverReady(source)
                    }
                }
            }
        }
    }
}

private fun createCoverCropFiles(context: Context, source: Uri): Pair<File, File>? = runCatching {
    val dir = File(context.cacheDir, "cover_crop").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val stamp = System.currentTimeMillis()
    val staged = File(dir, "src_$stamp.jpg")
    context.contentResolver.openInputStream(source)?.use { input ->
        staged.outputStream().use { out -> input.copyTo(out) }
    } ?: return null
    if (staged.length() <= 0L) {
        staged.delete()
        return null
    }
    val output = File(dir, "crop_$stamp.jpg").apply { createNewFile() }
    staged to output
}.getOrNull()

private fun buildCoverCropIntent(context: Context, source: Uri, output: Uri): Intent =
    Intent("com.android.camera.action.CROP").apply {
        setDataAndType(source, "image/*")
        clipData = ClipData.newRawUri("", source)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        putExtra("crop", "true")
        putExtra("aspectX", COVER_CROP_WIDTH)
        putExtra("aspectY", COVER_CROP_HEIGHT)
        putExtra("outputX", COVER_CROP_WIDTH)
        putExtra("outputY", COVER_CROP_HEIGHT)
        putExtra("scale", true)
        putExtra("scaleUpIfNeeded", true)
        putExtra("return-data", false)
        putExtra("outputFormat", Bitmap.CompressFormat.JPEG.toString())
        putExtra("noFaceDetection", true)
        putExtra(MediaStore.EXTRA_OUTPUT, output)
        val candidates = context.packageManager.queryIntentActivities(this, 0)
        for (info in candidates) {
            val pkg = info.activityInfo?.packageName ?: continue
            try {
                context.grantUriPermission(pkg, source, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                context.grantUriPermission(
                    pkg,
                    output,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
            }
        }
    }
