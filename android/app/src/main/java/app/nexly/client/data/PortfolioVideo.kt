package app.nexly.client.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import java.io.File

internal class ClipImportFailure : Exception()

/** Copy from a user selection. Keep both the original and its cover private to this profile. */
internal fun copyClip(context: Context, input: Uri, file: File, cover: File, description: String): MediaItem {
    try {
        require(input.scheme == "content")
        requireNotNull(context.contentResolver.openInputStream(input)).use { source ->
            file.outputStream().use { destination ->
                val buffer = ByteArray(64 * 1024)
                var bytes = 0L
                while (true) {
                    val n = source.read(buffer)
                    if (n == -1) break
                    bytes += n
                    require(bytes <= 128_000_000L)
                    destination.write(buffer, 0, n)
                }
            }
        }
        val reader = MediaMetadataRetriever()
        try {
            reader.setDataSource(file.absolutePath)
            require(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes")
            require(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) == "video/mp4")
            val width = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            require(width in 1..8192 && height in 1..8192)
            val bitmap = when {
                Build.VERSION.SDK_INT >= 27 -> reader.getScaledFrameAtTime(0,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 960, 960)
                width * height <= 4096 * 2160 -> reader.getFrameAtTime(0)
                else -> null
            }
            if (bitmap != null) try {
                cover.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it)) }
            } finally { bitmap.recycle() }
        } finally { reader.release() }
        return MediaItem("video", Uri.fromFile(file).toString(), cover.takeIf { it.isFile }?.let {
            Uri.fromFile(it).toString()
        }, description)
    } catch (_: Exception) {
        file.delete()
        cover.delete()
        throw ClipImportFailure()
    }
}
