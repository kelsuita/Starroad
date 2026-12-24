package com.kelsuita.starroad.auto.vector

import java.security.MessageDigest
import kotlin.math.sqrt

object TextNormalizer {
    private val TIME_PREFIX = Regex("^\\s*(?:\\d{1,2}-\\d{1,2}\\s+\\d{1,2}:\\d{1,2}|\\d{4}年\\d{1,2}月\\d{1,2}日)\\s*")
    private val SOURCE_MARK = Regex("^(auto|shortcut|manual)\\b\\s*", RegexOption.IGNORE_CASE)
    private val AMOUNT = Regex("[-+]?\\d+(?:\\.\\d+)?\\s*元|[¥￥]\\s*\\d+(?:\\.\\d+)?")
    private val ORDER_NO = Regex("(?:订单号|交易单号|商家订单号|商户订单号)\\s*[:：]?\\s*[A-Za-z0-9]{6,}")
    private val TAIL_NO = Regex("尾号\\s*\\d{4}")
    private val LONG_DIGITS = Regex("\\d{15,}")
    private val PHONE = Regex("1[3-9]\\d{9}")

    private val TEMPLATE_WORDS = arrayOf(
        "支付成功", "付款成功", "交易成功", "支付完成", "付款完成",
        "付款方式", "支付方式", "账单详情", "交易详情", "交易记录",
        "商家订单号", "商户订单号", "交易订单号", "订单号",
        "商品说明", "收款方", "付款方", "当前状态",
        "已存入零钱", "对方已收钱", "对方已收款",
        "支付时间", "创建时间", "交易时间", "到账时间",
        "支付金额", "实付金额", "合计", "小计",
        "银行卡", "储蓄卡", "信用卡", "余额", "零钱",
    )

    fun clean(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var s: String = raw
        s = TIME_PREFIX.replaceFirst(s, "")
        s = SOURCE_MARK.replaceFirst(s, "")
        s = PHONE.replace(s, "***")
        s = ORDER_NO.replace(s, " ")
        s = AMOUNT.replace(s, " ")
        s = TAIL_NO.replace(s, " ")
        s = LONG_DIGITS.replace(s, " ")
        s = toHalfWidth(s)
        for (w in TEMPLATE_WORDS) {
            if (s.contains(w)) s = s.replace(w, " ")
        }
        val sb = StringBuilder(s.length)
        for (c in s) {
            sb.append(if (isKeep(c)) c else ' ')
        }
        val out = sb.toString().replace(Regex("\\s+"), " ").trim()
        return if (out.length > VectorConfig.MAX_TEXT_LEN) out.substring(0, VectorConfig.MAX_TEXT_LEN).trim() else out
    }

    fun isUsable(core: String?): Boolean = !core.isNullOrBlank() && core.trim().length >= VectorConfig.MIN_TEXT_LEN

    fun sha1(text: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun isKeep(c: Char): Boolean =
        (c in '\u4E00'..'\u9FFF') || (c in 'a'..'z') || (c in 'A'..'Z') || (c in '0'..'9') || c == '-' || c == '_' || c == '*'

    private fun toHalfWidth(s: String): String {
        val chars = s.toCharArray()
        for (i in chars.indices) {
            val c = chars[i]
            if (c == '\u3000') chars[i] = ' '
            else if (c in '\uFF01'..'\uFF5E') chars[i] = (c.code - 0xFEE0).toChar()
        }
        return String(chars)
    }
}

object VectorCodec {
    fun l2Normalize(vec: FloatArray): FloatArray {
        var sum = 0.0
        for (v in vec) sum += v * v
        val norm = sqrt(sum).toFloat()
        if (norm > 1e-12f) {
            val inv = 1f / norm
            for (i in vec.indices) vec[i] *= inv
        }
        return vec
    }

    fun encodeF16(vec: FloatArray): ByteArray {
        val out = ByteArray(vec.size * 2)
        for (i in vec.indices) {
            val h = floatToHalf(vec[i])
            out[i * 2] = (h and 0xFF).toByte()
            out[i * 2 + 1] = ((h ushr 8) and 0xFF).toByte()
        }
        return out
    }

    fun decodeF16(bytes: ByteArray): FloatArray {
        val n = bytes.size / 2
        val out = FloatArray(n)
        for (i in 0 until n) {
            val h = (bytes[i * 2].toInt() and 0xFF) or ((bytes[i * 2 + 1].toInt() and 0xFF) shl 8)
            out[i] = halfToFloat(h)
        }
        return out
    }

    fun dot(a: FloatArray, b: FloatArray): Float {
        val n = minOf(a.size, b.size)
        var s = 0f
        for (i in 0 until n) s += a[i] * b[i]
        return s
    }

    fun halfToFloat(hbits: Int): Float {
        var mant = hbits and 0x03ff
        var exp = hbits and 0x7c00
        if (exp == 0x7c00) {
            exp = 0x3fc00
        } else if (exp != 0) {
            exp += 0x1c000
            if (mant == 0 && exp > 0x1c400) {
                return Float.fromBits(((hbits and 0x8000) shl 16) or (exp shl 13))
            }
        } else if (mant != 0) {
            exp = 0x1c400
            do {
                mant = mant shl 1
                exp -= 0x400
            } while ((mant and 0x400) == 0)
            mant = mant and 0x3ff
        }
        return Float.fromBits(((hbits and 0x8000) shl 16) or ((exp or mant) shl 13))
    }

    private fun floatToHalf(f: Float): Int {
        val fbits = f.toBits()
        val sign = (fbits ushr 16) and 0x8000
        var valBits = (fbits and 0x7fffffff) + 0x1000
        if (valBits >= 0x47800000) {
            if ((fbits and 0x7fffffff) >= 0x47800000) {
                if (valBits < 0x7f800000) return sign or 0x7c00
                return sign or 0x7c00 or ((fbits and 0x007fffff) ushr 13)
            }
            return sign or 0x7bff
        }
        if (valBits >= 0x38800000) return sign or ((valBits - 0x38000000) ushr 13)
        if (valBits < 0x33000000) return sign
        valBits = (fbits and 0x7fffffff) ushr 23
        return sign or (((fbits and 0x7fffff) or 0x800000) + (0x800000 ushr (valBits - 102)) ushr (126 - valBits))
    }
}
