package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.db.DetailEntity

/**
 * Unified multi-tag parsing/encoding across Starroad (`","`), Xiaoxing (`"，"` / `"、"`)
 * and legacy `IdListConvert` (`"[1]#[2]"`) representations.
 */
object TagCodec {
    private val SPLIT_REGEX = Regex("""[,，、;；\s]+""")
    private val ID_SPLIT_REGEX = Regex("""[,，、;；\s#\[\]]+""")

    fun splitTagNames(raw: String?): List<String> {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return emptyList()
        return text.split(SPLIT_REGEX)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    fun encodeTagIds(ids: Collection<Long>): String? {
        val cleaned = ids.filter { it > 0L }.distinct()
        return if (cleaned.isEmpty()) null else cleaned.joinToString(",")
    }

    fun parseTagIds(raw: String?, firstTagId: Long = 0L): List<Long> {
        val out = LinkedHashSet<Long>()
        val text = raw?.trim().orEmpty()
        if (text.isNotEmpty()) {
            text.split(ID_SPLIT_REGEX).forEach { part ->
                val id = part.trim().toLongOrNull()
                if (id != null && id > 0L) out += id
            }
        }
        if (out.isEmpty() && firstTagId > 0L) out += firstTagId
        return out.toList()
    }

    fun detailTagIds(d: DetailEntity): List<Long> = parseTagIds(d.tagIds, d.tagId)

    fun detailHasAnyTag(d: DetailEntity): Boolean =
        detailTagIds(d).isNotEmpty() || splitTagNames(d.tagName).isNotEmpty()
}
