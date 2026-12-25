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
import java.io.File
import java.util.concurrent.TimeUnit

class Saver(private val context: Context) {
    private val http = OkHttpClient.Builder().readTimeout(60, TimeUnit.SECONDS).build()

    fun save(url: String, name: String, kind: String, scale: Int, format: String): String {
        if (!url.startsWith("https://")) throw IllegalStateException("Nexly only saves a direct file.")
        if (url.contains(".m3u8", ignoreCase = true)) throw IllegalStateException("This video is a stream, not a file Nexly can save.")
        if (kind == "video" || (scale <= 1 && format == "jpeg")) return enqueue(url, name)
        val bytes = http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("Could not read the image")
            response.body?.bytes() ?: throw IllegalStateException("The image was empty")
        }
        val source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw IllegalStateException("This is not an image Nexly can scale")
        val longest = maxOf(source.width, source.height).coerceAtLeast(1)
        val factor = if (longest * scale > 4096) 4096f / longest else scale.toFloat()
        val width = (source.width * factor).toInt().coerceAtLeast(1)
        val height = (source.height * factor).toInt().coerceAtLeast(1)
        val scaled = try {
            if (width == source.width && height == source.height) source else Bitmap.createScaledBitmap(source, width, height, true)
        } catch (_: OutOfMemoryError) {
            source.recycle()
            throw IllegalStateException("This image is too large to scale on this phone")
        }
        if (scaled != source) source.recycle()
        val ext = when (format) {
            "png" -> "png"
            "webp" -> "webp"
            else -> "jpg"
        }
        val fileName = name.substringBeforeLast('.') + "-${scale}x.$ext"
        return try {
            writeImage(scaled, fileName, format)
        } finally {
            if (!scaled.isRecycled) scaled.recycle()
        }
    }

    private fun enqueue(url: String, name: String): String {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(name)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Nexly/$name")
        manager.enqueue(request)
        return "Saved to Downloads/Nexly"
    }

    private fun writeImage(bitmap: Bitmap, name: String, format: String): String {
        val mime = when (format) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }
        val compress = when (format) {
            "png" -> Bitmap.CompressFormat.PNG
            "webp" -> if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
            else -> Bitmap.CompressFormat.JPEG
        }
        val quality = if (format == "png") 100 else 92
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Nexly")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create the file")
            context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(compress, quality, it) }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            return "Saved to Pictures/Nexly"
        }
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
        val file = File(dir, name)
        file.outputStream().use { bitmap.compress(compress, quality, it) }
        return file.absolutePath
    }
}
