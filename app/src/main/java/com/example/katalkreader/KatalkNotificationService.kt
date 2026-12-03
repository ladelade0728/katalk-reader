package com.example.katalkreader

import android.app.Notification
import android.content.pm.ShortcutInfo
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 카카오톡이 올리는 알림을 읽어 MessageStore에 저장한다.
 * 알림만 읽기 때문에 카톡 채팅방을 열지 않으며, 따라서 읽음 표시가 뜨지 않는다.
 */
class KatalkNotificationService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != KAKAO_PACKAGE) return
        val notification = sbn.notification ?: return
        val extras = notification.extras

        val style = NotificationCompat.MessagingStyle
            .extractMessagingStyleFromNotification(notification)

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)
            ?.toString()?.takeIf { it.isNotBlank() }

        val roomKey = sbn.tag?.takeIf { it.isNotBlank() }
            ?: notification.group?.takeIf { it.isNotBlank() }
            ?: title
            ?: "unknown"

        var shortcutLabel: String? = null
        var channelName: String? = null
        runCatching {
            val ranking = Ranking()
            if (currentRanking?.getRanking(sbn.key, ranking) == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val info: ShortcutInfo? = ranking.conversationShortcutInfo
                    shortcutLabel = (info?.shortLabel ?: info?.longLabel)?.toString()
                }
                channelName = ranking.channel?.name?.toString()
            }
        }
        val convTitle = style?.conversationTitle?.toString()?.takeIf { it.isNotBlank() }
        val channelCandidate = channelName?.takeIf { it.isNotBlank() && it != "메시지" && it != "Messages" }
        val roomName = (convTitle
            ?: shortcutLabel?.takeIf { it.isNotBlank() }
            ?: channelCandidate).orEmpty()

        val dbg = StringBuilder()
        val time = SimpleDateFormat("MM/dd HH:mm:ss", Locale.getDefault()).format(Date(sbn.postTime))
        dbg.append("[$time]\n")
        dbg.append("▶ 방이름 = ${roomName.ifBlank { "(못 찾음)" }}\n")
        dbg.append("roomKey(tag) = ${sbn.tag}\n")
        dbg.append("title(=보낸사람) = $title\n")

        if (style != null && style.messages.isNotEmpty()) {
            style.messages.forEach { msg ->
                val person = msg.person?.name?.toString()?.takeIf { it.isNotBlank() }
                val sender = person ?: title ?: "(알 수 없음)"
                msg.person?.icon?.let { AvatarStore.saveIfAbsent(applicationContext, sender, it) }

                // 이모티콘 등 첨부 이미지 처리
                val dataUri = msg.dataUri
                val dataMime = msg.dataMimeType
                var imagePath = ""
                var text = msg.text?.toString().orEmpty()
                if (dataUri != null && dataMime?.startsWith("image") == true) {
                    imagePath = ImageStore.save(applicationContext, dataUri)
                    if (text.isBlank()) text = if (imagePath.isNotBlank()) "" else "[이모티콘]"
                }
                dbg.append("  · $sender | 내용=${text.take(30)} | mime=$dataMime | 이미지저장=${imagePath.isNotBlank()}\n")

                MessageStore.add(
                    applicationContext,
                    Message(
                        roomKey = roomKey,
                        roomName = roomName,
                        sender = sender,
                        text = text,
                        imagePath = imagePath,
                        time = if (msg.timestamp > 0) msg.timestamp else sbn.postTime
                    )
                )
            }
            runCatching { DebugLog.add(applicationContext, dbg.toString()) }
            return
        }

        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        dbg.append("  (MessagingStyle 없음) text=${text?.take(40)}\n")
        runCatching { DebugLog.add(applicationContext, dbg.toString()) }
        if (text == null) return
        MessageStore.add(
            applicationContext,
            Message(
                roomKey = roomKey,
                roomName = roomName,
                sender = title ?: "(알 수 없음)",
                text = text,
                imagePath = "",
                time = sbn.postTime
            )
        )
    }

    companion object {
        private const val KAKAO_PACKAGE = "com.kakao.talk"
    }
}
