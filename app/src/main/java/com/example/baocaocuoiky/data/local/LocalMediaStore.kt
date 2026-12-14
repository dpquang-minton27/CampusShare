package com.example.baocaocuoiky.data.local

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.Executors

object LocalMediaStore {
    private const val TAG = "LocalMediaStore"
    private const val MAX_IMAGE_BYTES = 15L * 1024L * 1024L
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var appContext: Context? = null

    fun initialize(context: Context) { appContext = context.applicationContext }

    fun persistPostImages(postId: String, rawUris: List<String>, onComplete: (List<String>) -> Unit) {
        val context = appContext
        if (context == null || rawUris.isEmpty()) { onComplete(rawUris); return }
        ioExecutor.execute {
            val safeId = postId.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val stored = rawUris.take(3).mapIndexed { index, raw ->
                val uri = runCatching { Uri.parse(raw) }.getOrNull()
                if (uri == null || uri.scheme in listOf("http", "https", "android.resource") ||
                    isAlreadyPrivateFile(context, uri)
                ) raw else copyToPrivateStorage(context, uri, "posts", "${safeId}_${index}")?.toString() ?: raw
            }
            mainHandler.post { onComplete(stored) }
        }
    }

    fun copyAvatar(context: Context, userId: String, source: Uri): Uri? {
        val safeId = userId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        return copyToPrivateStorage(context.applicationContext, source, "avatars", safeId)
    }

    private fun isAlreadyPrivateFile(context: Context, uri: Uri): Boolean {
        if (uri.scheme != "file") return false
        return uri.path?.startsWith(context.filesDir.absolutePath) == true
    }

    private fun copyToPrivateStorage(context: Context, source: Uri, folder: String, prefix: String): Uri? {
        if (source.scheme in listOf("http", "https", "android.resource")) return source
        var destination: File? = null
        return try {
            val mimeType = context.contentResolver.getType(source)
            val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "jpg"
            val directory = File(context.filesDir, "media/$folder")
            if (!directory.exists() && !directory.mkdirs()) return null
            val outputFile = File(directory, "${prefix}_${UUID.randomUUID()}.$extension")
            destination = outputFile
            val input = if (source.scheme == "file") {
                source.path?.let { FileInputStream(File(it)) }
            } else context.contentResolver.openInputStream(source)
            if (input == null) return null
            input.use { inputStream ->
                FileOutputStream(outputFile).use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val count = inputStream.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_IMAGE_BYTES) throw IllegalArgumentException("Ảnh vượt quá 15 MB.")
                        output.write(buffer, 0, count)
                    }
                    output.flush()
                }
            }
            Uri.fromFile(outputFile)
        } catch (error: Exception) {
            destination?.delete()
            Log.w(TAG, "Không thể sao chép ảnh vào bộ nhớ riêng: ${error.message}")
            null
        }
    }
}
