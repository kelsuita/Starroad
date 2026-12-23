package com.kelsuita.starroad.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

enum class AppLanguage(val nativeName: String, val pack: String) {
    FollowSystem("跟随系统", ""),
    SimplifiedChinese("简体中文", "zh-CN"),
    ;

    companion object {
        val selectable: List<AppLanguage> = listOf(FollowSystem, SimplifiedChinese)
    }
}

/**
 * Centralized UI string store backed by `assets/i18n/<pack>.json`.
 * [current] is Compose snapshot state so switching languages recomposes screens immediately.
 */
object Languages {
    var choice by mutableStateOf(AppLanguage.FollowSystem)
        private set

    var current by mutableStateOf(AppLanguage.SimplifiedChinese)
        private set

    private var packs: Map<AppLanguage, Map<String, String>> = emptyMap()

    fun attach(context: Context) {
        if (packs.isNotEmpty()) return
        val app = context.applicationContext
        packs = AppLanguage.entries
            .filter { it.pack.isNotEmpty() }
            .associateWith { language -> loadPack(app, language.pack) }
    }

    private fun loadPack(context: Context, code: String): Map<String, String> = runCatching {
        val text = context.assets.open("i18n/$code.json")
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        Json.parseToJsonElement(text).jsonObject.mapValues { it.value.jsonPrimitive.content }
    }.getOrDefault(emptyMap())

    fun set(value: AppLanguage) {
        choice = if (value in AppLanguage.selectable) value else AppLanguage.FollowSystem
        current = resolve(choice)
    }

    fun resolve(value: AppLanguage): AppLanguage = when (value) {
        AppLanguage.FollowSystem -> AppLanguage.SimplifiedChinese
        AppLanguage.SimplifiedChinese -> AppLanguage.SimplifiedChinese
    }

    fun tr(key: String): String = lookup(key)

    fun tr(key: String, vararg args: Any): String =
        String.format(Locale.ROOT, lookup(key), *args)

    private fun lookup(key: String): String {
        packs[current]?.get(key)?.let { return it }
        packs[AppLanguage.SimplifiedChinese]?.get(key)?.let { return it }
        return key
    }
}

fun tr(key: String): String = Languages.tr(key)

fun tr(key: String, vararg args: Any): String = Languages.tr(key, *args)
