package com.kelsuita.starroad.sync.lch

import java.io.File
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException

enum class LchImportStage(val labelKey: String) {
    READ("backup.error.stage.read"),
    DECRYPT("backup.error.stage.decrypt"),
    VERSION("backup.error.stage.version"),
    PARSE("backup.error.stage.parse"),
    VALIDATE("backup.error.stage.validate"),
    WRITE("backup.error.stage.write"),
}

class LchImportException(
    val stage: LchImportStage,
    val detail: String,
    val messageKey: String? = null,
    val messageArgs: Array<out Any> = emptyArray(),
    cause: Throwable? = null,
) : Exception(detail, cause)

data class DecryptedLchPayload(
    val entryName: String,
    val sourceVersion: String,
    val databaseBytes: ByteArray,
)

/**
 * Decrypts Xiaoxing 4.0.8 `.lch` archives (standard ZIP with WinZip AES-256 encryption).
 * Entry names are matched by pattern (`v4.0.8_*`) instead of hardcoding a single filename.
 */
object LchDecryptor {
    private val BACKUP_PASSWORD = charArrayOf(
        'E', 'u', 'I', 'D', 'l', '^', 'F', 'F', 's', '2', '9', 'x', '1', 's', 'w', '@',
    )
    private val VERSION_PATTERN = Regex("""^v(\d+\.\d+\.\d+)_""")
    private val SUPPORTED_VERSION_PATTERN = Regex("""^4\.0\.\d+$""")
    private const val MAX_DB_BYTES = 256 * 1024 * 1024L

    fun decrypt(file: File, passwordOverride: CharArray? = null): DecryptedLchPayload {
        if (!file.exists() || !file.isFile || file.length() == 0L) {
            throw LchImportException(
                stage = LchImportStage.READ,
                detail = "Empty or missing file",
                messageKey = "backup.error.empty_file",
            )
        }

        val zip = try {
            ZipFile(file, passwordOverride ?: BACKUP_PASSWORD)
        } catch (e: Exception) {
            throw LchImportException(
                stage = LchImportStage.DECRYPT,
                detail = e.message ?: "Invalid zip",
                messageKey = "backup.error.bad_zip",
                cause = e,
            )
        }

        val headers = try {
            if (!zip.isValidZipFile) {
                throw LchImportException(
                    stage = LchImportStage.READ,
                    detail = "Not a valid ZIP archive",
                    messageKey = "backup.error.bad_zip",
                )
            }
            zip.fileHeaders
        } catch (e: LchImportException) {
            throw e
        } catch (e: Exception) {
            throw LchImportException(
                stage = LchImportStage.READ,
                detail = e.message ?: "Failed reading ZIP headers",
                messageKey = "backup.error.bad_zip",
                cause = e,
            )
        }

        val dbHeader = headers
            .filter { !it.isDirectory }
            .firstOrNull { VERSION_PATTERN.containsMatchIn(it.fileName) }
            ?: headers.firstOrNull { !it.isDirectory }
            ?: throw LchImportException(
                stage = LchImportStage.READ,
                detail = "Archive contains no entries",
                messageKey = "backup.error.bad_zip",
            )

        val versionMatch = VERSION_PATTERN.find(dbHeader.fileName)
        val detectedVersion = versionMatch?.groupValues?.get(1) ?: "unknown"
        if (!SUPPORTED_VERSION_PATTERN.matches(detectedVersion)) {
            throw LchImportException(
                stage = LchImportStage.VERSION,
                detail = "Unsupported backup version: $detectedVersion (entry=${dbHeader.fileName})",
                messageKey = "backup.error.unsupported_version",
                messageArgs = arrayOf(detectedVersion),
            )
        }

        val bytes = try {
            zip.getInputStream(dbHeader).use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_DB_BYTES) {
                        throw LchImportException(
                            stage = LchImportStage.VALIDATE,
                            detail = "Database exceeds max allowed size",
                            messageKey = "backup.error.invalid_db",
                            messageArgs = arrayOf("size > 256 MiB"),
                        )
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        } catch (e: LchImportException) {
            throw e
        } catch (e: ZipException) {
            throw LchImportException(
                stage = LchImportStage.DECRYPT,
                detail = e.message ?: "Wrong password or corrupt entry",
                messageKey = "backup.error.bad_password",
                cause = e,
            )
        } catch (e: Exception) {
            throw LchImportException(
                stage = LchImportStage.DECRYPT,
                detail = e.message ?: "Failed decrypting archive",
                messageKey = "backup.error.bad_password",
                cause = e,
            )
        }

        if (bytes.isEmpty()) {
            throw LchImportException(
                stage = LchImportStage.VALIDATE,
                detail = "Decrypted database is empty",
                messageKey = "backup.error.empty_file",
            )
        }

        return DecryptedLchPayload(
            entryName = dbHeader.fileName,
            sourceVersion = detectedVersion,
            databaseBytes = bytes,
        )
    }
}
