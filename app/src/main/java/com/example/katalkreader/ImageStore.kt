package com.example.katalkreader

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/** 알림 메시지에 첨부된 이미지(이모티콘 등)를 앱 내부로 복사해 보관한다. */
object ImageStore {

    private fun dir(context: Context): File =
        File(context.filesDir, "emoticons").apply { mkdirs() }

    /**
     * content:// 주소의 이미지를 읽어 저장하고 파일 경로를 돌려준다.
     * 권한이 없어 못 읽으면 "" 반환.
     */
    fun save(context: Context, uri: Uri): String {
        val name = Integer.toHexString(uri.toString().hashCode()) + ".img"
        val f = File(dir(context), name)
        if (f.exists() && f.length() > 0) return f.absolutePath
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(f).use { input.copyTo(it) }
            }
            if (f.exists() && f.length() > 0) f.absolutePath else ""
        }.getOrDefault("")
    }
}
