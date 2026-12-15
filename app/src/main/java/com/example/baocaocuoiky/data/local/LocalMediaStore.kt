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
import java.io.IOException
import java.util.UUID
import java.util.concurrent.Executors

/** Copies user-selected media into app-private storage before it is referenced by persistent records. */
object LocalMediaStore {
    private const val TAG = "LocalMediaStore"
    private const val MAX_IMAGE_BYTES = 15L * 1024L * 1024L
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun persistPostImages(
        postId: String,
        rawUris: List<String>,
        onComplete: (Result<List<String>>) -> Unit
    ) {
        val context = appContext
        if (context == null) {
            mainHandler.post {
                onComplete(Result.failure(IllegalStateException("Bộ nhớ ảnh cục bộ chưa được khởi tạo.")))
            }
            return
        }
        if (rawUris.isEmpty()) {
            mainHandler.post { onComplete(Result.success(emptyList())) }
            return
        }

        ioExecutor.execute {
            val createdFiles = mutableListOf<File>()
            val safeId = postId.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val result = runCatching {
                rawUris.take(3).mapIndexed { index, raw ->
                    val uri = runCatching { Uri.parse(raw) }.getOrNull()
                        ?: throw IOException("Đường dẫn ảnh thứ ${index + 1} không hợp lệ.")
                    if (uri.toString().isBlank()) {
                        throw IOException("Đường dẫn ảnh thứ ${index + 1} không hợp lệ.")
                    }
                    if (uri.scheme in listOf("http", "https", "android.resource") ||
                        isAlreadyPrivateFile(context, uri)
                    ) {
                        raw
                    } else {
                        val storedUri = copyToPrivateStorage(
                            context, uri, "posts", "${safeId}_${index}"
                        ) ?: throw IOException("Không thể lưu ảnh thứ ${index + 1}. Hãy chọn lại ảnh.")
                        storedUri.path?.let(::File)?.takeIf { it.isFile }?.let(createdFiles::add)
                        storedUri.toString()
                    }
                }
            }
            if (result.isFailure) createdFiles.forEach { it.delete() }
            mainHandler.post { onComplete(result) }
        }
    }

    fun persistAvatar(
        context: Context,
        userId: String,
        source: Uri,
        onComplete: (Result<Uri>) -> Unit
    ) {
        val app = context.applicationContext
        ioExecutor.execute {
            val safeId = userId.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val result = runCatching {
                if (source.scheme in listOf("http", "https", "android.resource") ||
                    isAlreadyPrivateFile(app, source)
                ) {
                    source
                } else {
                    copyToPrivateStorage(app, source, "avatars", safeId)
                        ?: throw IOException("Không thể lưu ảnh đại diện. Hãy chọn lại ảnh.")
                }
            }
            mainHandler.post { onComplete(result) }
        }
    }

    private fun isAlreadyPrivateFile(context: Context, uri: Uri): Boolean {
        if (uri.scheme != "file") return false
        val path = uri.path ?: return false
        return path.startsWith(context.filesDir.absolutePath) && File(path).isFile
    }

    private fun copyToPrivateStorage(
        context: Context,
        source: Uri,
        folder: String,
        prefix: String
    ): Uri? {
        if (source.scheme in listOf("http", "https", "android.resource")) return source
        var destination: File? = null
        return try {
            val input = if (source.scheme == "file") {
                source.path?.let { FileInputStream(File(it)) }
            } else {
                context.contentResolver.openInputStream(source)
            } ?: return null

            val mimeType = context.contentResolver.getType(source)
            val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "jpg"
            val directory = File(context.filesDir, "media/$folder")
            if (!directory.exists() && !directory.mkdirs()) return null
            val outputFile = File(directory, "${prefix}_${UUID.randomUUID()}.$extension")
            destination = outputFile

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
                    if (total == 0L) throw IOException("Tệp ảnh rỗng.")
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
