package com.aihub.app.web

import android.Manifest
import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import android.webkit.WebView
import android.widget.Toast
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

object DownloadHandler {

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingBlobTokens = ConcurrentHashMap.newKeySet<String>()
    private const val MAX_BASE64_BYTES = 25 * 1024 * 1024 // 25 MB safety cap

    fun handleDownload(
        context: Context,
        webView: WebView,
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?
    ) {
        when {
            url.startsWith("blob:") -> fetchBlobViaJs(webView, url, mimeType)
            url.startsWith("data:") -> saveDataUrl(context, url, mimeType)
            url.startsWith("http://") || url.startsWith("https://") ->
                enqueueHttpDownload(context, url, userAgent, contentDisposition, mimeType)
            else -> showToast(context, "Неподдерживаемый тип ссылки для скачивания")
        }
    }

    private fun enqueueHttpDownload(
        context: Context,
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?
    ) {
        try {
            val fileName = sanitizeFileName(URLUtil.guessFileName(url, contentDisposition, mimeType))
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setMimeType(mimeType)
                val cookies = CookieManager.getInstance().getCookie(url)
                if (!cookies.isNullOrEmpty()) {
                    addRequestHeader("Cookie", cookies)
                }
                addRequestHeader("User-Agent", userAgent)
                setTitle(fileName)
                setDescription("Скачивание из AI Hub")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || hasLegacyStoragePermission(context)) {
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                } else {
                    setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
                }
            }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            showToast(context, "Скачивание: $fileName")
        } catch (e: Exception) {
            showToast(context, "Ошибка скачивания: ${e.localizedMessage ?: "unknown"}")
        }
    }

    private fun fetchBlobViaJs(webView: WebView, blobUrl: String, mimeType: String?) {
        val token = UUID.randomUUID().toString()
        pendingBlobTokens.add(token)
        // Expire unused token after 60s
        mainHandler.postDelayed({ pendingBlobTokens.remove(token) }, 60_000L)

        val escapedUrl = blobUrl.replace("\\", "\\\\").replace("'", "\\'")
        val fallbackMime = (mimeType ?: "application/octet-stream").replace("'", "")
        val js = """
            (function() {
                fetch('$escapedUrl')
                    .then(function(r) { return r.blob(); })
                    .then(function(blob) {
                        var reader = new FileReader();
                        reader.onloadend = function() {
                            var res = reader.result || '';
                            var base64 = res.indexOf(',') >= 0 ? res.split(',')[1] : res;
                            var mime = blob.type || '$fallbackMime';
                            var ext = (mime.split('/')[1] || 'bin').split(';')[0].replace(/[^a-z0-9]/gi, '');
                            AndroidBridge.saveBase64File('$token', base64, mime, 'ai_file_' + Date.now() + '.' + ext);
                        };
                        reader.readAsDataURL(blob);
                    })
                    .catch(function(err) { console.error('Blob download failed', err); });
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private fun saveDataUrl(context: Context, dataUrl: String, fallbackMime: String?) {
        val commaIndex = dataUrl.indexOf(',')
        if (commaIndex <= 0) {
            showToast(context, "Некорректный data: URL")
            return
        }
        val header = dataUrl.substring(5, commaIndex)
        val payload = dataUrl.substring(commaIndex + 1)
        val isBase64 = header.endsWith(";base64", ignoreCase = true)
        val mime = header.substringBefore(';').ifBlank { fallbackMime ?: "application/octet-stream" }
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "bin"
        val fileName = "ai_export_${System.currentTimeMillis()}.$ext"

        if (isBase64) {
            saveBase64Internal(context, payload, mime, fileName)
        } else {
            val bytes = Uri.decode(payload).toByteArray(Charsets.UTF_8)
            writeBytesAsync(context, bytes, mime, fileName)
        }
    }

    fun saveAuthorizedBase64File(
        context: Context,
        token: String,
        base64Data: String,
        mimeType: String,
        rawFileName: String
    ) {
        if (!pendingBlobTokens.remove(token)) {
            return // Reject unsolicited calls from untrusted pages
        }
        saveBase64Internal(context, base64Data, mimeType, rawFileName)
    }

    private fun saveBase64Internal(context: Context, base64Data: String, mimeType: String, rawFileName: String) {
        ioExecutor.execute {
            try {
                val estimatedSize = (base64Data.length * 3) / 4
                if (estimatedSize > MAX_BASE64_BYTES) {
                    showToast(context, "Файл слишком большой для blob-экспорта (>25 МБ)")
                    return@execute
                }
                val bytes = Base64.decode(base64Data, Base64.DEFAULT)
                val safeName = ensureExtension(sanitizeFileName(rawFileName), mimeType)
                writeBytes(context, bytes, mimeType, safeName)
            } catch (e: Exception) {
                showToast(context, "Не удалось сохранить файл: ${e.localizedMessage ?: "ошибка"}")
            }
        }
    }

    private fun writeBytesAsync(context: Context, bytes: ByteArray, mimeType: String, rawFileName: String) {
        ioExecutor.execute {
            try {
                writeBytes(context, bytes, mimeType, ensureExtension(sanitizeFileName(rawFileName), mimeType))
            } catch (e: Exception) {
                showToast(context, "Ошибка сохранения: ${e.localizedMessage ?: "ошибка"}")
            }
        }
    }

    private fun writeBytes(context: Context, bytes: ByteArray, mimeType: String, fileName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("MediaStore insert returned null")
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw IllegalStateException("Cannot open output stream")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            showToast(context, "Сохранено в Загрузки: $fileName")
        } else {
            val dir = if (hasLegacyStoragePermission(context)) {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            } else {
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            }
            dir.mkdirs()
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { it.write(bytes) }
            showToast(context, "Сохранено: ${outFile.name}")
        }
    }

    private fun hasLegacyStoragePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun sanitizeFileName(name: String): String {
        return name.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80).ifEmpty { "download.bin" }
    }

    private fun ensureExtension(name: String, mimeType: String): String {
        if (name.contains('.') && !name.endsWith('.')) return name
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "bin"
        return "$name.$ext"
    }

    private fun showToast(context: Context, message: String) {
        mainHandler.post {
            Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
        }
    }
}
