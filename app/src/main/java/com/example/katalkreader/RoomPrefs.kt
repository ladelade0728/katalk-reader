package com.example.katalkreader

import android.content.Context

/** 방별 상단고정 / 숨김 / 이름(별칭) 설정을 roomKey 기준으로 저장한다. */
object RoomPrefs {
    private const val PREFS = "room_prefs"
    private const val KEY_PINNED = "pinned"
    private const val KEY_HIDDEN = "hidden"
    private const val ALIAS_PREFS = "room_alias"

    private fun sp(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun aliasSp(context: Context) =
        context.getSharedPreferences(ALIAS_PREFS, Context.MODE_PRIVATE)

    fun pinned(context: Context): Set<String> =
        sp(context).getStringSet(KEY_PINNED, emptySet()).orEmpty().toSet()

    fun hidden(context: Context): Set<String> =
        sp(context).getStringSet(KEY_HIDDEN, emptySet()).orEmpty().toSet()

    fun setPinned(context: Context, roomKey: String, value: Boolean) =
        update(context, KEY_PINNED, roomKey, value)

    fun setHidden(context: Context, roomKey: String, value: Boolean) =
        update(context, KEY_HIDDEN, roomKey, value)

    private fun update(context: Context, key: String, roomKey: String, value: Boolean) {
        val cur = sp(context).getStringSet(key, emptySet()).orEmpty().toMutableSet()
        if (value) cur.add(roomKey) else cur.remove(roomKey)
        sp(context).edit().putStringSet(key, cur).apply()
    }

    @Suppress("UNCHECKED_CAST")
    fun aliases(context: Context): Map<String, String> =
        aliasSp(context).all.mapNotNull { (k, v) ->
            (v as? String)?.let { k to it }
        }.toMap()

    fun setAlias(context: Context, roomKey: String, name: String) {
        val e = aliasSp(context).edit()
        if (name.isBlank()) e.remove(roomKey) else e.putString(roomKey, name.trim())
        e.apply()
    }
}
