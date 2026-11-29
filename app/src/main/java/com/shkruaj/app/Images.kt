package com.shkruaj.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

private const val MAX_SIDE = 1280
private const val MAX_IMAGE_BYTES = 300_000

fun imageFile(context: Context, name: String) = File(File(context.filesDir, "images").apply { mkdirs() }, name)
fun newImageName() = UUID.randomUUID().toString() + ".jpg"

/**
 * Verkleinert ein Galeriebild und speichert es als JPEG. Dabei fallen Standortdaten
 * und der Videoteil von Live-Fotos weg. Gibt den Dateinamen zurück oder null.
 */
fun importImage(context: Context, uri: Uri): String? = try {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE * 2) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val source = resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options) }!!
    val orientation = try {
        resolver.openInputStream(uri)!!.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    } catch (e: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
    }
    var side = MAX_SIDE
    var result: ByteArray
    do {
        val scale = minOf(1f, side.toFloat() / maxOf(source.width, source.height))
        val m = Matrix(matrix).apply { preScale(scale, scale) }
        val scaled = Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
        // Durchsichtige Bereiche weiß füllen
        val flat = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        Canvas(flat).apply { drawColor(Color.WHITE); drawBitmap(scaled, 0f, 0f, null) }
        var quality = 85
        do {
            val out = ByteArrayOutputStream()
            flat.compress(Bitmap.CompressFormat.JPEG, quality, out)
            result = out.toByteArray()
            quality -= 10
        } while (result.size > MAX_IMAGE_BYTES && quality >= 45)
        side = side * 3 / 4
    } while (result.size > MAX_IMAGE_BYTES && side > 200)
    val name = newImageName()
    imageFile(context, name).writeBytes(result)
    name
} catch (e: Exception) {
    null
} catch (e: OutOfMemoryError) {
    null
}
