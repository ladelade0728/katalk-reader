package com.example.katalkreader

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * 수신 메시지를 앱 내부 저장소(다른 앱이 못 읽음)에 JSON Lines 형식으로 쌓아둔다.
 * 같은 메시지가 여러 번 들어오는 걸 막기 위해 (시간|방|보낸이|내용|이미지) 키로 중복을 거른다.
 */
object MessageStore {
    private const val FILE_NAME = "messages.jsonl"
    private const val PER_ROOM_MAX = 2000  // 방마다 최근 N개 보관 (상단고정 방은 예외)

    private val seen = HashSet<String>()
    private var initialized = false

    private fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    private fun key(m: Message): String =
        "${m.time}|${m.roomKey}|${m.sender}|${m.text}|${m.imagePath}"

    @Synchronized
    private fun ensureInit(context: Context) {
        if (initialized) return
        loadAllInternal(context).forEach { seen.add(key(it)) }
        initialized = true
    }

    /** 새 메시지 저장. 이미 있던 메시지면 false. */
    @Synchronized
    fun add(context: Context, message: Message): Boolean {
        if (message.text.isBlank() && message.imagePath.isBlank()) return false
        ensureInit(context)
        if (!seen.add(key(message))) return false

        val obj = JSONObject().apply {
            put("roomKey", message.roomKey)
            put("roomName", message.roomName)
            put("sender", message.sender)
            put("text", message.text)
            put("imagePath", message.imagePath)
            put("time", message.time)
        }
        file(context).appendText(obj.toString() + "\n")
        return true
    }

    @Synchronized
    fun loadAll(context: Context): List<Message> {
        ensureInit(context)
        val list = loadAllInternal(context)
        // 방별로 최근 PER_ROOM_MAX개만 보관. 단, 상단고정한 방은 전부 보관(삭제 제외).
        val pinned = RoomPrefs.pinned(context)
        var trimmedAny = false
        val kept = ArrayList<Message>()
        list.groupBy { it.roomKey }.forEach { (room, msgs) ->
            if (room in pinned || msgs.size <= PER_ROOM_MAX) {
                kept.addAll(msgs)
            } else {
                kept.addAll(msgs.sortedByDescending { it.time }.take(PER_ROOM_MAX))
                trimmedAny = true
            }
        }
        if (!trimmedAny) return list
        val result = kept.sortedBy { it.time }
        rewrite(context, result)
        return result
    }

    private fun rewrite(context: Context, list: List<Message>) {
        val sb = StringBuilder()
        list.forEach { m ->
            val obj = JSONObject().apply {
                put("roomKey", m.roomKey)
                put("roomName", m.roomName)
                put("sender", m.sender)
                put("text", m.text)
                put("imagePath", m.imagePath)
                put("time", m.time)
            }
            sb.append(obj.toString()).append("\n")
        }
        file(context).writeText(sb.toString())
        seen.clear()
        list.forEach { seen.add(key(it)) }
    }

    private fun loadAllInternal(context: Context): List<Message> {
        val f = file(context)
        if (!f.exists()) return emptyList()
        return f.readLines().mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            runCatching {
                val o = JSONObject(line)
                val sender = o.optString("sender")
                Message(
                    roomKey = o.optString("roomKey").ifBlank { o.optString("room").ifBlank { sender } },
                    roomName = o.optString("roomName"),
                    sender = sender,
                    text = o.optString("text"),
                    imagePath = o.optString("imagePath"),
                    time = o.optLong("time")
                )
            }.getOrNull()
        }
    }

    @Synchronized
    fun clear(context: Context) {
        file(context).delete()
        seen.clear()
        initialized = false
    }
}
