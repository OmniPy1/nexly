package app.nexly.client.data

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

/** User-selected local export sizes. Requests only use the URL returned by X. */
val photoSizes = listOf("upscale", "original", "large", "medium", "small")
val photoFormats = listOf("jpg", "png", "webp")

class Saver(private val context: Context) {
    private val http = OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).followRedirects(false).build()

    /** Resize after fetching the exact authorized image. Never guess an alternate CDN path. */
    fun saveImage(url: String, name: String, size: String, format: String, onProgress: (Float) -> Unit): String {
        require(size in photoSizes && format in photoFormats)
        require(url.startsWith("https://") && (
            url.contains("pbs.twimg.com") || url.contains("redd.it") ||
            url.contains("imgur.com") || url.endsWith(".jpg") || url.endsWith(".jpeg") ||
            url.endsWith(".png") || url.endsWith(".webp") || url.endsWith(".gif")
        ))
        val contents = fetch(url, onProgress)
        val bytes = if (size == "upscale") upscale(contents, format) else {
            val limit = when (size) { "large" -> 2048; "medium" -> 1200; "small" -> 680; else -> 0 }
            reencode(contents, format, limit)
        }
        onProgress(1f)
        return writeImage(bytes, "${name.substringBeforeLast('.')}-$size.${ext(format)}", format)
    }

    /** Queues a video variant with the system DownloadManager. Returns the download id. */
    fun enqueueVideo(url: String, name: String): Long {
        require(url.startsWith("https://") && (
            url.contains("video.twimg.com") || url.contains("v.redd.it") ||
            url.endsWith(".mp4") || url.contains(".mp4")
        ))
        if (url.contains(".m3u8", ignoreCase = true)) throw IllegalStateException("This video is a stream, not a file Nexly can save.")
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(name)
            .setMimeType("video/mp4")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Nexly/$name")
        return manager.enqueue(request)
    }

    /** (status, progress) for a DownloadManager job: status is "saving", "done" or "failed". */
    fun videoProgress(id: Long): Pair<String, Float> {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        manager.query(DownloadManager.Query().setFilterById(id))?.use { cursor ->
            if (!cursor.moveToFirst()) return "failed" to 0f
            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val done = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val fraction = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
            return when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> "done" to 1f
                DownloadManager.STATUS_FAILED -> "failed" to fraction
                else -> "saving" to fraction
            }
        }
        return "failed" to 0f
    }

    private fun fetch(url: String, onProgress: (Float) -> Unit): ByteArray {
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("Could not read the file (${response.code})")
            val body = response.body ?: throw IllegalStateException("The file was empty")
            val total = body.contentLength()
            val maximum = 16L * 1024 * 1024
            check(total <= maximum) { "The image is too large to export." }
            val out = ByteArrayOutputStream(if (total > 0) total.toInt() else 64 * 1024)
            val buffer = ByteArray(32 * 1024)
            var read = 0L
            body.byteStream().use { input ->
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    check(read + n <= maximum) { "The image is too large to export." }
                    out.write(buffer, 0, n)
                    read += n
                    if (total > 0) onProgress((read.toFloat() / total).coerceIn(0f, 0.99f))
                }
            }
            return out.toByteArray()
        }
    }

    private fun decode(bytes: ByteArray): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val maxPixels = minOf(16_000_000L, Runtime.getRuntime().maxMemory() / 24)
        check(bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth.toLong() * bounds.outHeight <= maxPixels) {
            "This image is too large to export safely on this device."
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IllegalStateException("This image could not be read.")
    }

    private fun upscale(bytes: ByteArray, format: String): ByteArray {
        val source = decode(bytes)
        val longest = maxOf(source.width, source.height).coerceAtLeast(1)
        val maxEdge = kotlin.math.sqrt((Runtime.getRuntime().maxMemory() / 24).toDouble()).toInt().coerceAtMost(4096)
        val target = minOf(longest * 2, maxEdge)
        check(target > longest) { "This image is already at the maximum export size for this device." }
        val factor = target.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(source, (source.width * factor).toInt().coerceAtLeast(1), (source.height * factor).toInt().coerceAtLeast(1), true)
        if (scaled != source) source.recycle()
        val out = ByteArrayOutputStream()
        scaled.compress(compressFormat(format), if (format == "png") 100 else 92, out)
        scaled.recycle()
        return out.toByteArray()
    }

    private fun reencode(bytes: ByteArray, format: String, limit: Int): ByteArray {
        val source = decode(bytes)
        val longest = maxOf(source.width, source.height).coerceAtLeast(1)
        val factor = if (limit in 1 until longest) limit.toFloat() / longest else 1f
        val scaled = if (factor == 1f) source else Bitmap.createScaledBitmap(source, (source.width * factor).toInt().coerceAtLeast(1), (source.height * factor).toInt().coerceAtLeast(1), true)
        if (scaled != source) source.recycle()
        val out = ByteArrayOutputStream()
        scaled.compress(compressFormat(format), if (format == "png") 100 else 92, out)
        scaled.recycle()
        return out.toByteArray()
    }

    private fun writeImage(bytes: ByteArray, name: String, format: String): String {
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, mime(format))
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Nexly")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create the file")
            try {
                checkNotNull(context.contentResolver.openOutputStream(uri)).use { it.write(bytes) }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                check(context.contentResolver.update(uri, values, null, null) == 1)
            } catch (e: Exception) {
                context.contentResolver.delete(uri, null, null)
                throw e
            }
            return "Saved to Pictures/Nexly"
        }
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
        val file = File(dir, name)
        file.writeBytes(bytes)
        return file.absolutePath
    }

    /** Writes a rendered PNG to the cache folder for sharing. */
    fun cachePng(bitmap: Bitmap, name: String): File {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, name)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    private fun cdnFormat(format: String) = when (format) { "png" -> "png"; "webp" -> "webp"; else -> "jpg" }
    private fun ext(format: String) = cdnFormat(format)
    private fun mime(format: String) = when (format) { "png" -> "image/png"; "webp" -> "image/webp"; else -> "image/jpeg" }

    @Suppress("DEPRECATION")
    private fun compressFormat(format: String) = when (format) {
        "png" -> Bitmap.CompressFormat.PNG
        "webp" -> if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        else -> Bitmap.CompressFormat.JPEG
    }
}
