# 우리 앱 코드는 작으니 통째로 보존 (반사/직렬화로 깨지는 것 방지)
-keep class com.example.katalkreader.** { *; }

# NotificationListenerService 하위 클래스 보존
-keep class * extends android.service.notification.NotificationListenerService { *; }
