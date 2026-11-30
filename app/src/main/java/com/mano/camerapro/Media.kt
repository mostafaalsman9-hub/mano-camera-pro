package com.mano.camerapro

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

object Media {
    /** Memory-safe pixel budget for editing on this device. */
    fun editPixelBudget(): Int = (Runtime.getRuntime().maxMemory() / 64).toInt().coerceIn(6_000_000, 32_000_000)

    fun loadPixels(ctx: Context, uri: Uri, maxPix: Int): Bitmap? {
        return try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            var s = 1
            while (o.outWidth.toLong() * o.outHeight / (s.toLong() * s) > maxPix) s *= 2
            val o2 = BitmapFactory.Options().apply { inSampleSize = s }
            var bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) } ?: return null
            val orient = ctx.contentResolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
            val deg = when (orient) { ExifInterface.ORIENTATION_ROTATE_90 -> 90f; ExifInterface.ORIENTATION_ROTATE_180 -> 180f; ExifInterface.ORIENTATION_ROTATE_270 -> 270f; else -> 0f }
            if (deg != 0f) bmp = Ops.rotate(bmp, deg)
            if (bmp.config != Bitmap.Config.ARGB_8888) bmp = bmp.copy(Bitmap.Config.ARGB_8888, false)
            bmp
        } catch (e: Throwable) { null }
    }

    fun load(ctx: Context, uri: Uri, maxSide: Int): Bitmap? {
        return try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            var s = 1
            while (max(o.outWidth, o.outHeight) / (s * 2) >= maxSide) s *= 2
            val o2 = BitmapFactory.Options().apply { inSampleSize = s }
            var bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) } ?: return null
            val orient = ctx.contentResolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
            val deg = when (orient) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (deg != 0f) bmp = Ops.rotate(bmp, deg)
            if (bmp.config != Bitmap.Config.ARGB_8888) bmp = bmp.copy(Bitmap.Config.ARGB_8888, false)
            Ops.scaleDown(bmp, maxSide)
        } catch (e: Throwable) { null }
    }

    /** Saves a JPEG into Pictures/ManoCamera. Returns the saved Uri, or null on failure. */
    fun save(ctx: Context, bmp: Bitmap, png: Boolean = false): Uri? {
        val ext = if (png) ".png" else ".jpg"; val mime = if (png) "image/png" else "image/jpeg"
        val fmt = if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val name = "MANO_" + System.currentTimeMillis() + ext
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                val v = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ManoCamera")
                }
                val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return null
                ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(fmt, 95, it) }
                uri
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "ManoCamera")
                dir.mkdirs()
                val f = File(dir, name)
                FileOutputStream(f).use { bmp.compress(fmt, 95, it) }
                val v = ContentValues().apply {
                    put(MediaStore.Images.Media.DATA, f.absolutePath)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                }
                ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)
            }
        } catch (e: Throwable) { null }
    }
}
