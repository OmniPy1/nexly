package app.nexly.client

import android.net.Uri
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.nexly.client.data.Account
import app.nexly.client.data.ClipImportFailure
import app.nexly.client.data.LocalNetwork
import java.io.File
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrivateMediaTest {
    @Test fun importInspectAndRemovePrivateMedia() {
        val runner = InstrumentationRegistry.getInstrumentation()
        val context = runner.targetContext
        val account = Account("local-" + UUID.randomUUID(), "Media test", "testing")
        val journal = LocalNetwork(context, account)
        val shared = File(context.cacheDir, "shared").apply { mkdirs() }
        val source = File(shared, "test-" + UUID.randomUUID() + ".mp4")
        fun ownFile(path: String) = File(requireNotNull(Uri.parse(path).path))
        fun uri(file: File) = FileProvider.getUriForFile(context, context.packageName + ".share", file)
        val image = File(shared, "test-" + UUID.randomUUID() + ".webp")
        try {
            runner.context.assets.open("clip.mp4").use { input -> source.outputStream().use { input.copyTo(it) } }
            journal.postVideo("Local clip", null, null, uri(source), "Solid blue")
            val restored = LocalNetwork(context, account)
            val post = restored.home("", account.id, null).posts.first()
            val media = post.media.single()
            assertTrue(media.isVideo)
            assertEquals("Solid blue", media.alt)
            val saved = ownFile(media.url)
            val cover = ownFile(requireNotNull(media.preview))
            assertArrayEquals(source.readBytes(), saved.readBytes())
            assertTrue(cover.length() > 0L)
            assertFalse(media.canDownload)
            restored.remove("", post.id)
            assertFalse(saved.exists() || cover.exists())
            assertTrue(source.isFile)
            context.resources.openRawResource(R.drawable.alpine).use { input -> image.outputStream().use { input.copyTo(it) } }
            val portrait = ownFile(journal.storeArtwork(uri(image), "portrait"))
            val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(portrait.absolutePath, options)
            assertTrue(options.outWidth in 1..640 && options.outHeight in 1..640)
            assertTrue(runCatching { journal.postVideo("Invalid", null, null, uri(image), "") }
                .exceptionOrNull() is ClipImportFailure)
            journal.clear()
            assertFalse(portrait.exists())
        } finally {
            journal.clear()
            source.delete()
            image.delete()
        }
    }
}
