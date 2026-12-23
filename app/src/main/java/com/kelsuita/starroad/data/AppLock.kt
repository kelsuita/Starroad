package com.kelsuita.starroad.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Device-local app lock options. Never written into backup archives and never restored from one. */
data class AppLockSettings(
    val enabled: Boolean = false,
    val autoLockSeconds: Int = AppLock.DEFAULT_AUTO_LOCK_SECONDS,
    val lockOnScreenOff: Boolean = true,
    val allowScreenshots: Boolean = true,
    val persistUnlocked: Boolean = false,
    val lockAfterReboot: Boolean = true,
    val biometricEnabled: Boolean = false,
    val biometricRequireConfirmation: Boolean = false,
    val biometricTimeoutSeconds: Long = AppLock.DEFAULT_BIOMETRIC_TIMEOUT_SECONDS,
    val autoUnlockBiometric: Boolean = true,
    val hasPin: Boolean = false,
    val pinLength: Int = 0,
)

object AppLock {
    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 6
    const val MIN_PASSWORD_LENGTH = 4
    const val MAX_PASSWORD_LENGTH = 128

    const val AUTO_LOCK_NEVER = -1
    const val DEFAULT_AUTO_LOCK_SECONDS = 60
    val AutoLockChoices = listOf(0, 60, 300, 900, 1800, 3600, 14400, AUTO_LOCK_NEVER)

    const val BIOMETRIC_NEVER = -1L
    const val DEFAULT_BIOMETRIC_TIMEOUT_SECONDS = 14L * 24 * 60 * 60
    val BiometricTimeoutChoices = listOf(
        0L,
        8L * 60 * 60,
        24L * 60 * 60,
        7L * 24 * 60 * 60,
        14L * 24 * 60 * 60,
        BIOMETRIC_NEVER,
    )

    const val PIN_FREE_ATTEMPTS = 5
    const val PIN_WARN_ATTEMPTS = 3

    private const val VERSION_LEGACY = "v1"
    private const val VERSION_PEPPERED = "v2"
    private const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    private const val HMAC = "HmacSHA256"

    fun remainingFreeAttempts(failedAttempts: Int): Int =
        (PIN_FREE_ATTEMPTS - failedAttempts).coerceAtLeast(0)

    fun warnsAttemptsLeft(failedAttempts: Int, retryAfterMillis: Long): Boolean =
        retryAfterMillis <= 0L && failedAttempts in PIN_WARN_ATTEMPTS until PIN_FREE_ATTEMPTS

    fun pinLockoutMillis(failedAttempts: Int): Long {
        if (failedAttempts < PIN_FREE_ATTEMPTS) return 0L
        val steps = (failedAttempts - PIN_FREE_ATTEMPTS).coerceAtMost(5)
        return (30_000L shl steps).coerceAtMost(15 * 60_000L)
    }

    fun usable(settings: AppLockSettings): Boolean = settings.hasPin

    fun normalizeAutoLockSeconds(value: Int): Int = when {
        value in AutoLockChoices -> value
        value <= 0 -> 0
        value <= 15 -> 0
        value <= 60 -> 60
        value <= 300 -> 300
        value <= 900 -> 900
        value <= 1800 -> 1800
        value <= 3600 -> 3600
        else -> 14400
    }

    fun normalizeBiometricTimeoutSeconds(value: Long): Long =
        if (value in BiometricTimeoutChoices) value else DEFAULT_BIOMETRIC_TIMEOUT_SECONDS

    fun biometricExpired(lastPinUnlockAt: Long, now: Long, timeoutSeconds: Long): Boolean {
        if (timeoutSeconds < 0L) return false
        if (timeoutSeconds == 0L) return true
        if (lastPinUnlockAt <= 0L || now < lastPinUnlockAt) return true
        return now - lastPinUnlockAt >= timeoutSeconds * 1_000L
    }

    fun rebootedSinceUnlock(
        storedBootCount: Int,
        currentBootCount: Int,
        storedElapsedMs: Long,
        currentElapsedMs: Long,
    ): Boolean {
        if (storedBootCount < 0 || currentBootCount < 0 || storedBootCount != currentBootCount) return true
        return storedElapsedMs <= 0L || currentElapsedMs < storedElapsedMs
    }

    fun isAsciiDigit(ch: Char): Boolean = ch in '0'..'9'

    fun normalizePin(pin: String): String? =
        pin.takeIf { it.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && it.all(::isAsciiDigit) }

    fun normalizePassword(password: String): String? =
        password.takeIf { it.length in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH }

    fun hashPin(
        pin: String,
        random: SecureRandom = SecureRandom(),
        pepper: ByteArray? = null,
    ): String {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val digest = derive(pin, salt, ITERATIONS)
        val stored = if (pepper == null) digest else applyPepper(digest, pepper)
        val encoder = Base64.getEncoder()
        val version = if (pepper == null) VERSION_LEGACY else VERSION_PEPPERED
        return listOf(version, ITERATIONS.toString(), encoder.encodeToString(salt), encoder.encodeToString(stored))
            .joinToString("$")
    }

    fun needsPepper(stored: String): Boolean = stored.startsWith("$VERSION_LEGACY$")

    fun verifyPin(pin: String, stored: String, pepper: ByteArray? = null): Boolean {
        val parts = stored.split("$")
        if (parts.size != 4) return false
        val peppered = when (parts[0]) {
            VERSION_LEGACY -> false
            VERSION_PEPPERED -> true
            else -> return false
        }
        if (peppered && pepper == null) return false
        val iterations = parts[1].toIntOrNull()?.takeIf { it in 1..1_000_000 } ?: return false
        val salt = runCatching { Base64.getDecoder().decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { Base64.getDecoder().decode(parts[3]) }.getOrNull() ?: return false
        val base = derive(pin, salt, iterations)
        val actual = if (peppered) applyPepper(base, pepper!!) else base
        return MessageDigest.isEqual(expected, actual)
    }

    private fun applyPepper(digest: ByteArray, pepper: ByteArray): ByteArray =
        Mac.getInstance(HMAC).run {
            init(SecretKeySpec(pepper, HMAC))
            doFinal(digest)
        }

    fun shouldLock(enabled: Boolean, autoLockSeconds: Int, backgroundedForMillis: Long): Boolean {
        if (!enabled) return false
        if (autoLockSeconds < 0) return false
        if (backgroundedForMillis < 0L) return true
        return backgroundedForMillis >= autoLockSeconds.coerceAtLeast(0) * 1_000L
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
