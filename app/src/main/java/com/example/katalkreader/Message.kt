package com.example.katalkreader

/**
 * 하나의 수신 메시지.
 * roomKey   = 방 식별자(알림 tag). 같은 방 묶는 기준.
 * roomName  = 알림에서 알아낸 방 이름. 없으면 "".
 * sender    = 보낸 사람.
 * text      = 글 내용 (이모티콘만 온 경우 "[이모티콘]" 등).
 * imagePath = 이모티콘 등 첨부 이미지 파일 경로. 없으면 "".
 */
data class Message(
    val roomKey: String,
    val roomName: String,
    val sender: String,
    val text: String,
    val imagePath: String,
    val time: Long
)
