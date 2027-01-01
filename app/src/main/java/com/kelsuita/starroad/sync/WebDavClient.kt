package com.kelsuita.starroad.sync

import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.URL
import java.net.URLEncoder
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

internal class SyncError(val key: String, val arg: String? = null) : Exception(arg ?: key)

internal data class WebDavBackup(val name: String, val modified: Long, val length: Long, val href: String)

internal fun davModifiedTime(value: String?): Long = runCatching {
    ZonedDateTime.parse(value.orEmpty().trim(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
}.getOrDefault(0L)

internal fun encodeWebDavPathSegments(path: String): String {
    if (path.isEmpty()) return ""
    val hasLeadingSlash = path.startsWith('/')
    val hasTrailingSlash = path.endsWith('/')
    val encoded = path.split('/')
        .filter { it.isNotEmpty() }
        .joinToString("/") { seg ->
            URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
        }
    return buildString {
        if (hasLeadingSlash) append('/')
        append(encoded)
        if (hasTrailingSlash && encoded.isNotEmpty()) append('/')
    }
}

internal class WebDavClient(
    private val root: String,
    private val username: String,
    private val password: String,
) {
    private val http = sharedHttp

    suspend fun listBackups(folder: String, extension: String): List<WebDavBackup> =
        listFiles(folder) { it.endsWith(extension, ignoreCase = true) }

    suspend fun listFiles(
        folder: String,
        acceptName: (String) -> Boolean,
    ): List<WebDavBackup> = withContext(Dispatchers.IO) {
        val base = URL(normalizeRoot(root))
        var directory = resolve(base, encodeWebDavPathSegments(folder))
        val backups = ArrayList<WebDavBackup>()
        val visited = LinkedHashSet<String>()
        while (visited.add(directory.toString())) {
            ensureActive()
            if (visited.size > MAX_PAGES) throw SyncError("webdav.error_http", "pages")
            if (visited.size > 1) delay(200L)
            val page = request(directory, "PROPFIND", ALL_PROP, "1")
            backups += parseBackups(page.body, acceptName)
            directory = page.next?.let {
                URL(directory.toURI().resolve(it).toString()).also { next ->
                    requireSameOrigin(base, next)
                }
            } ?: break
        }
        backups.sortedWith(compareByDescending<WebDavBackup> { it.modified }.thenByDescending { it.name })
    }

    suspend fun ensureFolder(folder: String) = withContext(Dispatchers.IO) {
        val base = URL(normalizeRoot(root))
        ensureCollection(resolve(base, folder))
    }

    suspend fun upload(folder: String, name: String, file: File, mediaType: String = "application/octet-stream") =
        withContext(Dispatchers.IO) {
            val base = URL(normalizeRoot(root))
            ensureCollection(resolve(base, folder))
            val target = resolve(base, folder + name)
            val request = Request.Builder().url(target)
                .put(file.asRequestBody(mediaType.toMediaType()))
                .header("Authorization", authorization())
                .header("User-Agent", USER_AGENT)
                .build()
            runInterruptible {
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw httpError(response.code)
                }
            }
        }

    suspend fun delete(backup: WebDavBackup) = withContext(Dispatchers.IO) {
        val base = URL(normalizeRoot(root))
        val target = resolve(base, backup.href)
        val request = Request.Builder().url(target)
            .delete()
            .header("Authorization", authorization())
            .header("User-Agent", USER_AGENT)
            .build()
        runInterruptible {
            http.newCall(request).execute().use { response ->
                if (response.code == 404 || response.code == 410) return@use
                if (!response.isSuccessful) throw httpError(response.code)
            }
        }
    }

    suspend fun download(backup: WebDavBackup, output: File, limit: Long = MAX_BACKUP_BYTES) = withContext(Dispatchers.IO) {
        if (backup.length > limit) throw SyncError("webdav.error_download")
        val base = URL(normalizeRoot(root))
        val url = resolve(base, backup.href)
        val request = Request.Builder().url(url)
            .header("Authorization", authorization())
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        runInterruptible {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw httpError(response.code)
                val body = response.body
                body.byteStream().use { input ->
                    output.outputStream().use { out ->
                        val buffer = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > limit) throw SyncError("webdav.error_download")
                            out.write(buffer, 0, count)
                        }
                        if (backup.length > 0 && total != backup.length) throw SyncError("webdav.error_download")
                    }
                }
            }
        }
    }

    private fun httpError(code: Int): SyncError =
        if (code == 401 || code == 403) SyncError("webdav.error_auth")
        else SyncError("webdav.error_http", code.toString())

    private fun parseBackups(xml: String, acceptName: (String) -> Boolean): List<WebDavBackup> {
        if (xml.contains("<!DOCTYPE", ignoreCase = true)) throw SyncError("webdav.error_http", "doctype")
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        runCatching { factory.isExpandEntityReferences = false }
        runCatching { factory.isXIncludeAware = false }
        val document = factory.newDocumentBuilder().parse(xml.byteInputStream())
        val nodes = document.getElementsByTagNameNS(DAV_NS, "response")
        return (0 until nodes.length).mapNotNull { index ->
            val element = nodes.item(index) as? org.w3c.dom.Element ?: return@mapNotNull null
            val href = element.child("href")?.textContent?.trim() ?: return@mapNotNull null
            val propstatNodes = element.getElementsByTagNameNS(DAV_NS, "propstat")
            val propstats = (0 until propstatNodes.length)
                .mapNotNull { propstatNodes.item(it) as? org.w3c.dom.Element }
            val properties = if (propstats.isEmpty()) listOfNotNull(element.child("prop"))
            else propstats.filter { isSuccessStatus(it.child("status")?.textContent) }.mapNotNull { it.child("prop") }
            if (properties.isEmpty()) return@mapNotNull null
            fun property(key: String) = properties.firstNotNullOfOrNull { it.child(key) }
            if (property("resourcetype")?.child("collection") != null) return@mapNotNull null
            val name = Uri.decode(href.substringAfterLast('/'))
            if (name.isBlank() || !acceptName(name)) return@mapNotNull null
            val length = property("getcontentlength")?.textContent?.trim()?.toLongOrNull() ?: 0L
            val timestamp = davModifiedTime(property("getlastmodified")?.textContent)
            WebDavBackup(name, timestamp, length, href)
        }
    }

    private data class DavPage(val body: String, val next: String?)

    private suspend fun request(url: URL, method: String, body: String, depth: String): DavPage = runInterruptible {
        val req = Request.Builder().url(url)
            .method(method, body.toRequestBody(XML_MEDIA_TYPE.toMediaType()))
            .header("Authorization", authorization())
            .header("Depth", depth)
            .header("User-Agent", USER_AGENT)
            .build()
        http.newCall(req).execute().use { response ->
            if (response.code != 207 && !response.isSuccessful) {
                throw httpError(response.code)
            }
            val text = readLimited(response.body.byteStream(), MAX_DAV_XML_BYTES.toLong())
                .toString(Charsets.UTF_8).takeIf { it.isNotBlank() }
                ?: throw SyncError("webdav.error_http", response.code.toString())
            DavPage(text, nextLink(response.header("Link")))
        }
    }

    private fun nextLink(header: String?): String? = header
        ?.split(',')
        ?.map(String::trim)
        ?.firstOrNull { it.contains("rel=\"next\"", ignoreCase = true) }
        ?.substringAfter('<', "")
        ?.substringBefore('>')
        ?.takeIf { it.isNotBlank() }

    private fun isSuccessStatus(status: String?): Boolean {
        val code = status?.trim()?.split(' ', limit = 3)?.getOrNull(1)?.toIntOrNull() ?: return false
        return code in 200..299
    }

    private fun authorization() = "Basic " + Base64.getEncoder()
        .encodeToString("$username:$password".toByteArray(Charsets.UTF_8))

    private fun readLimited(input: InputStream, limit: Long): ByteArray {
        input.use { stream ->
            val output = ByteArrayOutputStream(minOf(limit, 8192L).toInt())
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                if (total > limit) throw SyncError("webdav.error_download")
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        }
    }

    private fun resolve(base: URL, relative: String): URL {
        val uri = try {
            base.toURI().resolve(relative)
        } catch (_: IllegalArgumentException) {
            base.toURI().resolve(encodeWebDavPathSegments(relative))
        }
        val url = uri.toURL()
        requireSameOrigin(base, url)
        return url
    }

    private suspend fun ensureCollection(directory: URL) = runInterruptible {
        val request = Request.Builder().url(directory)
            .method("MKCOL", ByteArray(0).toRequestBody())
            .header("Authorization", authorization())
            .header("User-Agent", USER_AGENT)
            .build()
        http.newCall(request).execute().use { response ->
            if (response.code !in 200..299 && response.code != 405) throw httpError(response.code)
        }
    }

    private fun requireSameOrigin(base: URL, candidate: URL) {
        if (candidate.protocol != base.protocol ||
            !candidate.host.equals(base.host, ignoreCase = true) ||
            effectivePort(candidate) != effectivePort(base) ||
            candidate.userInfo != null
        ) throw SyncError("webdav.error_host")
    }

    private fun effectivePort(url: URL): Int = if (url.port != -1) url.port else url.defaultPort

    private fun org.w3c.dom.Node.child(name: String) =
        (this as? org.w3c.dom.Element)?.getElementsByTagNameNS(DAV_NS, name)?.item(0)

    private fun normalizeRoot(value: String): String {
        val trimmed = value.trim().ifEmpty { WebDavSettings.DEFAULT_URL }
        val parsed = Uri.parse(trimmed)
        if (parsed.scheme != "https") throw SyncError("webdav.error_https")
        if (parsed.host == null || parsed.userInfo != null) throw SyncError("webdav.error_url")
        return if (trimmed.endsWith('/')) trimmed else "$trimmed/"
    }

    fun close() {
        runCatching { http.connectionPool.evictAll() }
    }

    companion object {
        private val sharedHttp: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(2, TimeUnit.MINUTES)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
        private const val USER_AGENT = "Starroad/1.0"
        private const val DAV_NS = "DAV:"
        private const val XML_MEDIA_TYPE = "text/xml; charset=utf-8"
        private const val MAX_BACKUP_BYTES = 384L * 1024 * 1024
        private const val MAX_DAV_XML_BYTES = 4 * 1024 * 1024
        private const val MAX_PAGES = 20
        private const val ALL_PROP =
            """<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:allprop/></d:propfind>"""
    }
}
