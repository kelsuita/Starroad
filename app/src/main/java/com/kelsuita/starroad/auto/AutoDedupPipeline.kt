package com.kelsuita.starroad.auto

import java.util.Calendar

/**
 * Pure 5-layer cross-screen deduplication helpers modeled on Xiaoxing's `AutoService.g()` /
 * `AutoService.f()` / `ParserModel.getString()` / `c3.q.P/Q` pipeline:
 *
 * - Layer 1 (Screen fingerprint & transition): builds a noise-resistant `#`-joined screen
 *   fingerprint dropping trailing 2 items when list size > 5 and ignoring >20-char pure-ASCII
 *   order/serial IDs; compares common prefix ratio >= 0.5f to detect same-screen stability.
 * - Layer 2 (Result signature): joins rule/type/amount/asset/remark/time into a stable key so
 *   repeated scans on the same screen silently skip duplicate popups.
 * - Layer 3 (Platform short-circuit): Douyin / JD / Meituan 60s same-amount auto-source guard.
 * - Layer 4 (DB Q/P): no-time -> configured window (default 1 min) on auto source (`source = 1`);
 *   with-time -> minute-start..+60s across all sources + `detail_link` group sum check.
 * - Layer 5 (Hit branch + global 500ms throttle): Toast-only vs edit-sheet with banner.
 */
object AutoDedupPipeline {

    private val LONG_ASCII_ID_REGEX = Regex("^[a-zA-Z0-9+/=\\-_.*~!@#\$%^&()\\[\\]{}|;:,<>?/\\\\\"']*\$")

    val SHORT_CIRCUIT_PACKAGES: Set<String> = setOf(
        "com.ss.android.ugc.aweme",
        "com.ss.android.ugc.lifeservices",
        "com.jingdong.app.mall",
        "com.sankuai.meituan",
    )

    /**
     * Modeled on Xiaoxing's `AutoService.g()`:
     * - Starts with the first non-empty text; joins subsequent items with `#`.
     * - Drops the last 2 items when size > 5 (volatile footer/ads).
     * - Keeps all strings of length <= 20; drops strings > 20 chars that are pure ASCII
     *   identifiers (order IDs, transaction numbers, URLs).
     */
    fun buildScreenFingerprint(texts: List<String>): String {
        val cleaned = texts.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return ""
        val sb = StringBuilder(cleaned[0])
        val limit = if (cleaned.size > 5) cleaned.size - 2 else cleaned.size
        for (i in 1 until limit) {
            val s = cleaned[i]
            if (s.length <= 20 || !LONG_ASCII_ID_REGEX.matches(s)) {
                sb.append('#').append(s)
            }
        }
        return sb.toString()
    }

    /**
     * Modeled on Xiaoxing's `AutoService.f()`:
     * Returns true if the common prefix ratio `prefixLen / min(a.length, b.length) >= 0.5f`.
     */
    fun isSameScreen(prevFingerprint: String, currFingerprint: String): Boolean {
        val minLen = minOf(prevFingerprint.length, currFingerprint.length)
        if (minLen == 0) return false
        var matched = 0
        while (matched < minLen && prevFingerprint[matched] == currFingerprint[matched]) {
            matched++
        }
        return (matched.toFloat() / minLen.toFloat()) >= 0.5f
    }

    /**
     * Layer-2 parsed-result signature (modeled on `ParserModel.getString`).
     */
    fun buildResultSignature(
        pkg: String,
        detailType: Int,
        amountCents: Long,
        assetText: String,
        remark: String,
        timeRaw: String,
    ): String = "$pkg#$detailType#$amountCents#${assetText.trim()}#${remark.trim()}#${timeRaw.trim()}"

    /**
     * Computes `[minuteStartMs, minuteStartMs + 59_999L]` for Xiaoxing's Layer-4 `c3.q.P`
     * minute-window matching when a transaction timestamp was parsed from the screen.
     */
    fun minuteWindow(timeMs: Long): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMs
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        return start to (start + 59_999L)
    }

    /**
     * Global throttle (500ms default, matching Xiaoxing `q2.d.x(500)`).
     */
    class GlobalThrottle(private val intervalMs: Long = 500L) {
        @Volatile
        private var lastPassMs: Long = 0L

        fun tryAcquire(nowMs: Long = System.currentTimeMillis()): Boolean {
            if (nowMs - lastPassMs < intervalMs) return false
            lastPassMs = nowMs
            return true
        }
    }
}
