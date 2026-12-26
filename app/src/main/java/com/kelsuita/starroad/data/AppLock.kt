package com.kelsuita.starroad.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters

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

    private const val ALGORITHM = "argon2id"
    private const val ARGON2_VERSION = Argon2Parameters.ARGON2_VERSION_13
    private const val MEMORY_KIB = 19_456 // 19 MiB (OWASP recommended mobile baseline)
    private const val ITERATIONS = 3
    private const val PARALLELISM = 1
    private const val SALT_BYTES = 16
    private const val HASH_BYTES = 32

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

    /**
     * Hashes [pin] with Argon2id (RFC 9106) and a random 16-byte salt into a self-describing PHC
     * string (`argon2id$v=19$m=...,t=...,p=...$<salt>$<hash>`). Independent of Android Keystore so
     * restoring app data on another device still verifies the original password.
     */
    fun hashPin(
        pin: String,
        random: SecureRandom = SecureRandom(),
    ): String {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val digest = deriveArgon2id(pin, salt, MEMORY_KIB, ITERATIONS, PARALLELISM)
        val encoder = Base64.getEncoder()
        return listOf(
            ALGORITHM,
            "v=$ARGON2_VERSION",
            "m=$MEMORY_KIB,t=$ITERATIONS,p=$PARALLELISM",
            encoder.encodeToString(salt),
            encoder.encodeToString(digest),
        ).joinToString("$")
    }

    fun verifyPin(pin: String, stored: String): Boolean {
        val parts = stored.split("$")
        if (parts.size != 5 || parts[0] != ALGORITHM) return false
        val version = parts[1].removePrefix("v=").toIntOrNull()
        if (version != ARGON2_VERSION) return false
        val params = parts[2].split(",").associate { entry ->
            val kv = entry.split("=")
            if (kv.size != 2) return false
            kv[0] to kv[1].toIntOrNull()
        }
        val memoryKiB = params["m"]?.takeIf { it in 1024..262_144 } ?: return false
        val iterations = params["t"]?.takeIf { it in 1..20 } ?: return false
        val parallelism = params["p"]?.takeIf { it in 1..8 } ?: return false
        val salt = runCatching { Base64.getDecoder().decode(parts[3]) }.getOrNull()
            ?.takeIf { it.size in 8..64 } ?: return false
        val expected = runCatching { Base64.getDecoder().decode(parts[4]) }.getOrNull()
            ?.takeIf { it.size == HASH_BYTES } ?: return false
        val actual = deriveArgon2id(pin, salt, memoryKiB, iterations, parallelism)
        return MessageDigest.isEqual(expected, actual)
    }

    fun shouldLock(enabled: Boolean, autoLockSeconds: Int, backgroundedForMillis: Long): Boolean {
        if (!enabled) return false
        if (autoLockSeconds < 0) return false
        if (backgroundedForMillis < 0L) return true
        return backgroundedForMillis >= autoLockSeconds.coerceAtLeast(0) * 1_000L
    }

    private fun deriveArgon2id(
        pin: String,
        salt: ByteArray,
        memoryKiB: Int,
        iterations: Int,
        parallelism: Int,
    ): ByteArray {
        val passwordBytes = pin.toByteArray(Charsets.UTF_8)
        return try {
            val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(ARGON2_VERSION)
                .withMemoryAsKB(memoryKiB)
                .withIterations(iterations)
                .withParallelism(parallelism)
                .withSalt(salt)
                .build()
            val out = ByteArray(HASH_BYTES)
            Argon2BytesGenerator().apply {
                init(params)
                generateBytes(passwordBytes, out, 0, out.size)
            }
            out
        } finally {
            passwordBytes.fill(0)
        }
    }
}
