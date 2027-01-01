package app.moneygoesbrr.record

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.math.min
import kotlin.math.sqrt

/** Enough to read small print, also on a long receipt. */
private const val MOST_PIXELS = 2_000_000.0
private const val LONGEST_SIDE = 3_000.0

/** The free AI's helper takes a million letters, and sending a picture as text makes it a third longer. */
private const val MOST_BYTES = 700_000

/**
 * The picture at [uri] as a JPEG that is small enough to send. It is drawn again, so the place and time that a
 * camera hides in a photo stay on the phone. Throws [IOException].
 */
fun readPicture(files: ContentResolver, uri: Uri): ByteArray {
    val picture = try {
        decode(files, uri)
    } catch (e: RuntimeException) {
        // The app the picture comes from can fail in its own ways.
        throw IOException(e)
    }
    for (quality in listOf(85, 65, 45, 25)) {
        val out = ByteArrayOutputStream()
        picture.compress(Bitmap.CompressFormat.JPEG, quality, out)
        if (out.size() <= MOST_BYTES) return out.toByteArray()
    }
    throw IOException("Too large")
}

private fun scaleFor(width: Int, height: Int) =
    minOf(1.0, sqrt(MOST_PIXELS / (width.toDouble() * height)), LONGEST_SIDE / maxOf(width, height))

private fun decode(files: ContentResolver, uri: Uri): Bitmap {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        // This also turns a photo that was taken sideways.
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(files, uri)) { decoder, info, _ ->
            val scale = scaleFor(info.size.width, info.size.height)
            decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }.onWhite()
    }
    fun <T> open(block: (java.io.InputStream) -> T) = (files.openInputStream(uri) ?: throw FileNotFoundException()).use(block)
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open { BitmapFactory.decodeStream(it, null, size) }
    if (size.outWidth <= 0) throw IOException("Not a picture")
    val scale = scaleFor(size.outWidth, size.outHeight)
    val options = BitmapFactory.Options().apply { inSampleSize = (1 / scale).toInt() }
    val rough = open { BitmapFactory.decodeStream(it, null, options) } ?: throw IOException("Not a picture")
    val rest = min(1.0, scaleFor(rough.width, rough.height))
    return rough.scale((rough.width * rest).toInt().coerceAtLeast(1), (rough.height * rest).toInt().coerceAtLeast(1)).onWhite()
}

/** A JPEG has no see-through parts, and they would turn black. */
private fun Bitmap.onWhite(): Bitmap {
    if (!hasAlpha()) return this
    val page = createBitmap(width, height)
    Canvas(page).apply { drawColor(Color.WHITE); drawBitmap(this@onWhite, 0f, 0f, null) }
    return page
}
