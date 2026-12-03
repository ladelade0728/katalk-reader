package com.example.katalkreader

import android.content.Context
import java.io.File

/** 최근 카톡 알림의 원본 정보를 몇 개만 보관한다 (문제 확인용). */
object DebugLog {
    private const val FILE_NAME = "debug_last.txt"
    private const val SEPARATOR = "\n=====\n"
    private const val MAX_ENTRIES = 6

    @Synchronized
    fun add(context: Context, entry: String) {
        val f = File(context.filesDir, FILE_NAME)
        val old = if (f.exists()) f.readText().split(SEPARATOR).filter { it.isNotBlank() } else emptyList()
        val kept = (listOf(entry) + old).take(MAX_ENTRIES)
        f.writeText(kept.joinToString(SEPARATOR))
    }

    @Synchronized
    fun read(context: Context): String {
        val f = File(context.filesDir, FILE_NAME)
        return if (f.exists()) f.readText() else "아직 기록된 알림이 없어요."
    }
}
