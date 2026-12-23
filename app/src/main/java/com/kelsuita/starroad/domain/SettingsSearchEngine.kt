package com.kelsuita.starroad.domain

/**
 * Pure entry model for settings search (zero Android / Compose dependencies).
 */
internal data class SettingsSearchEntry<R>(
    val key: String,
    val title: String,
    val subtitle: String,
    val keywords: List<String>,
    val route: R,
    val flashKey: String? = null,
)

/**
 * Pure substring/token matcher and deterministic scorer for settings search.
 */
internal object SettingsSearchEngine {
    private val whitespaceRegex = Regex("\\s+")

    fun <R> filter(
        entries: List<SettingsSearchEntry<R>>,
        rawQuery: String,
    ): List<SettingsSearchEntry<R>> {
        val normalized = rawQuery.trim().lowercase()
        if (normalized.isEmpty()) return emptyList()
        val tokens = normalized.split(whitespaceRegex).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()

        return entries.mapIndexedNotNull { index, entry ->
            val score = scoreEntry(entry, normalized, tokens)
            if (score > 0) IndexedMatch(index, score, entry) else null
        }
            .sortedWith(compareByDescending<IndexedMatch<R>> { it.score }.thenBy { it.index })
            .map { it.entry }
    }

    private fun <R> scoreEntry(
        entry: SettingsSearchEntry<R>,
        normalizedQuery: String,
        tokens: List<String>,
    ): Int {
        val title = entry.title.lowercase()
        val subtitle = entry.subtitle.lowercase()
        val keywords = entry.keywords.map { it.lowercase() }

        // Every token must match at least one of title, subtitle, or keywords.
        for (token in tokens) {
            val matched = title.contains(token) ||
                subtitle.contains(token) ||
                keywords.any { it.contains(token) }
            if (!matched) return 0
        }

        var score = 0
        if (title == normalizedQuery) score += 1000
        if (title.startsWith(normalizedQuery)) score += 500
        if (title.contains(normalizedQuery)) score += 300
        if (tokens.all { title.contains(it) }) score += 150
        if (keywords.any { it == normalizedQuery || tokens.contains(it) }) score += 120

        for (token in tokens) {
            if (title.contains(token)) score += 60
            if (keywords.any { it.contains(token) }) score += 40
            if (subtitle.contains(token)) score += 20
        }

        return score
    }

    private data class IndexedMatch<R>(
        val index: Int,
        val score: Int,
        val entry: SettingsSearchEntry<R>,
    )
}
