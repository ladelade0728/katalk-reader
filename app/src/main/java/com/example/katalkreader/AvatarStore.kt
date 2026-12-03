package com.example.katalkreader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.drawable.IconCompat
import java.io.File
import java.io.FileOutputStream

/** 보낸 사람 프로필 이미지를 알림에서 꺼내 앱 내부에 저장/제공한다. */
object AvatarStore {

    private fun dir(context: Context): File =
        File(context.filesDir, "avatars").apply { mkdirs() }

    private fun fileFor(context: Context, sender: String): File =
        File(dir(context), Integer.toHexString(sender.hashCode()) + ".png")

    fun saveIfAbsent(context: Context, sender: String, icon: IconCompat) {
        val f = fileFor(context, sender)
        if (f.exists()) return
        runCatching {
            val drawable = icon.loadDrawable(context) ?: return
            val bmp = toBitmap(drawable) ?: return
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
        }
    }

    fun path(context: Context, sender: String): String? {
        val f = fileFor(context, sender)
        return if (f.exists()) f.absolutePath else null
    }

    private fun toBitmap(d: Drawable): Bitmap? {
        if (d is BitmapDrawable && d.bitmap != null) return d.bitmap
        val w = d.intrinsicWidth.takeIf { it > 0 } ?: 120
        val h = d.intrinsicHeight.takeIf { it > 0 } ?: 120
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        d.setBounds(0, 0, w, h)
        d.draw(canvas)
        return bmp
    }
}
