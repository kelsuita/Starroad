package com.kelsuita.starroad

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertTrue
import org.junit.Test

class I18nTest {
    @Test
    fun zhCnPackIsValidAndCoversLiteralTrCalls() {
        val packFile = listOf(
            File("src/main/assets/i18n/zh-CN.json"),
            File("app/src/main/assets/i18n/zh-CN.json"),
        ).first { it.exists() }
        val json = Json.parseToJsonElement(packFile.readText(Charsets.UTF_8)).jsonObject
        val keys = json.keys
        assertTrue("zh-CN pack must contain app.name", "app.name" in keys)
        json.values.forEach { it.jsonPrimitive.content }

        val srcDir = listOf(
            File("src/main/java"),
            File("app/src/main/java"),
        ).first { it.exists() }
        val regex = Regex("""\btr\("([^"$]+)"""")
        val missing = mutableSetOf<String>()
        srcDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = file.readText(Charsets.UTF_8)
                regex.findAll(text).forEach { m ->
                    val key = m.groupValues[1]
                    if (key !in keys) missing += "$key (${file.name})"
                }
            }
        assertTrue("Missing i18n keys: $missing", missing.isEmpty())
    }
}
