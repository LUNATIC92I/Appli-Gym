package com.banaye.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Photos gardées dans l'espace privé de l'application : aucune autre application ne peut les lire, et la position GPS est retirée. */
@Singleton class PhotoStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val dir get() = File(context.filesDir, "photos").apply { mkdirs() }
    fun file(name: String) = File(dir, File(name).name)
    /** Fichier provisoire que l'appareil photo peut remplir. */
    fun capture() = File(File(context.cacheDir, "capture").apply { mkdirs() }, "photo.jpg")
    suspend fun import(uri: Uri, maxSide: Int = 1600): String? = withContext(Dispatchers.IO) {
        runCatching {
            val r = context.contentResolver; val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; r.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, o) }
            require(o.outWidth > 0 && o.outHeight > 0); var s = 1; while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= maxSide) s *= 2
            val b = r.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) }!!
            val turn = r.openInputStream(uri)!!.use { ExifInterface(it).rotationDegrees }; val k = minOf(1f, maxSide.toFloat() / maxOf(b.width, b.height))
            val out = if (turn == 0 && k == 1f) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postScale(k, k); postRotate(turn.toFloat()) }, true)
            val name = "${UUID.randomUUID()}.jpg"; file(name).outputStream().use { check(out.compress(Bitmap.CompressFormat.JPEG, 88, it)) }; capture().delete(); name
        }.getOrNull()
    }
    fun delete(name: String) { file(name).delete() }
}
