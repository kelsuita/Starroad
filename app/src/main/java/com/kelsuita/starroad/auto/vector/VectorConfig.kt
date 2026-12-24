package com.kelsuita.starroad.auto.vector

import android.content.Context
import androidx.core.content.edit

object VectorConfig {
    private const val PREFS = "starroad_vector_prefs"
    private const val KEY_ENABLED = "vector_category_enabled"
    private const val KEY_MODEL_READY = "vector_model_ready"
    private const val KEY_PREDICT_SUB = "vector_predict_sub_enabled"
    private const val KEY_LEARN_LOCAL = "vector_learn_local_tx"
    private const val KEY_LEARN_BG = "vector_learn_background_save"
    private const val KEY_LAST_LEARN = "vector_last_learn_time"

    const val MODEL_VERSION = "bge-small-zh-v1.5-int8-v1"
    const val MODEL_ASSET = "vector/bge-small-zh-v1.5-int8.onnx"
    const val VOCAB_ASSET = "vector/vocab.txt"
    const val PRESET_HEAD_ASSET = "vector/preset_head_v1.bin"
    const val EMBED_DIM = 512
    const val MIN_TEXT_LEN = 2
    const val MAX_TEXT_LEN = 64
    const val TOP_K = 5
    const val HIGH_THRESHOLD = 0.50f
    const val LOW_THRESHOLD = 0.38f

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_ENABLED, true)
    fun setEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_ENABLED, v) }

    fun isModelReady(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_MODEL_READY, false)
    fun setModelReady(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_MODEL_READY, v) }

    fun predictSubEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PREDICT_SUB, true)
    fun setPredictSubEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_PREDICT_SUB, v) }

    fun learnLocalTx(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_LEARN_LOCAL, true)
    fun setLearnLocalTx(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_LEARN_LOCAL, v) }

    fun learnBackgroundSave(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_LEARN_BG, true)
    fun setLearnBackgroundSave(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_LEARN_BG, v) }

    fun lastLearnTime(ctx: Context): Long = prefs(ctx).getLong(KEY_LAST_LEARN, 0L)
    fun setLastLearnTime(ctx: Context, ms: Long) = prefs(ctx).edit { putLong(KEY_LAST_LEARN, ms) }
}
