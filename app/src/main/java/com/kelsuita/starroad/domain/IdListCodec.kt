package com.kelsuita.starroad.domain

/**
 * Xiaoxing `IdListConvert` codec (`[1]#[2]`), also tolerant of comma/space separated ids.
 */
object IdListCodec {
    fun parse(raw: String?): List<Long> = TagCodec.parseTagIds(raw)

    fun encode(ids: Collection<Long>): String? {
        val cleaned = ids.filter { it > 0L }.distinct()
        return if (cleaned.isEmpty()) null else cleaned.joinToString("#") { "[$it]" }
    }
}
