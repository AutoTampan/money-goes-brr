package app.moneygoesbrr.record

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [26, 36])
class PicturesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file = File(context.cacheDir, "test-picture")
    private fun read() = readPicture(context.contentResolver, Uri.fromFile(file))
    private fun write(picture: Bitmap) = file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test fun shrinksALargePhoto() {
        write(createBitmap(3_000, 4_000).apply { eraseColor(Color.RED) })
        val small = BitmapFactory.decodeByteArray(read(), 0, read().size)
        assertTrue("${small.width} x ${small.height}", small.width * small.height <= 2_000_000 && small.width > 1_000)
        assertEquals(0.75, small.width.toDouble() / small.height, 0.01)
    }

    @Test fun aSmallOneStaysAsLargeAndSeeThroughTurnsWhite() {
        write(createBitmap(200, 300))
        val bytes = read()
        assertEquals(listOf(0xFF, 0xD8, 0xFF), bytes.take(3).map { it.toInt() and 0xFF })
        val same = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertEquals(200 to 300, same.width to same.height)
        assertEquals(Color.WHITE, same.getPixel(100, 100))
    }

    @Test fun otherFilesAreRefused() {
        file.writeText("not a picture")
        assertThrows(IOException::class.java) { read() }
        file.delete()
        assertThrows(IOException::class.java) { read() }
    }
}
