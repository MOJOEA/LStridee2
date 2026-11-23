package com.example.lstridee

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.example.lstridee.data.model.ChatSessionManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class MyFirebaseMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        // 1. ดึงข้อมูลทั้งหมดจากก้อน data (รองรับ Data-only Payload จาก Backend)
        val roomIdFromNotification = remoteMessage.data["roomId"]
        val senderId = remoteMessage.data["senderId"]
        val messageText = remoteMessage.data["messageText"] ?: ""
        val title = remoteMessage.data["title"] ?: remoteMessage.notification?.title ?: "ข้อความใหม่"
        val body = messageText.ifEmpty { remoteMessage.notification?.body ?: "" }

        // 2. เช็คกันแจ้งเตือนเด้งใส่เครื่องคนส่งเอง (ดึง uid จาก Firebase Custom Token ที่ล็อกอินไว้)
        val currentUserId = getCurrentUserId()
        if (senderId != null && senderId == currentUserId) {
            Log.d("FCM_SERVICE", "ข้อความของเราเอง ($senderId) ข้ามการแจ้งเตือน")
            return
        }

        // 3. เช็คว่าผู้ใช้กำลังเปิด "ห้องแชทเดียวกัน" อยู่บนหน้าจอจริงๆ ไหม
        val isViewingSameChatRoom = (roomIdFromNotification != null &&
                roomIdFromNotification == ChatSessionManager.currentActiveRoomId)

        if (!isViewingSameChatRoom) {
            // ถ้าไม่ได้เปิดหน้าแชท หรือเปิดแชท "คนละห้อง" อยู่ -> ให้เด้งแบนเนอร์เตือน
            showNotification(title, body, roomIdFromNotification)
        } else {
            Log.d("FCM_SERVICE", "กำลังเปิดห้องแชท $roomIdFromNotification อยู่พอดี ไม่ต้องเด้งป๊อปอัพ")
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FCM_SERVICE", "Refreshed FCM Token: $token")
        // หากมีการเก็บ FCM Token ลง Backend สามารถเรียก API อัปเดตตรงนี้ได้
    }

    private fun showNotification(title: String, body: String, roomId: String?) {
        // เช็คสิทธิ์แจ้งเตือนสำหรับ Android 13 (API 33) ขึ้นไป
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                Log.w("FCM_SERVICE", "ไม่มีสิทธิ์ POST_NOTIFICATIONS ไม่สามารถแสดงแบนเนอร์ได้")
                return
            }
        }

        val channelId = "chat_notification_channel"
        val channelName = "Chat Messages"

        // ตั้งค่าให้เมื่อคลิกที่แบนเนอร์ แล้วเด้งไปที่ MainActivity พร้อมส่ง roomId ไปให้ AppRouter จัดการต่อ
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra("roomId", roomId)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        // ใช้ roomId.hashCode() เป็น requestCode เพื่อไม่ให้ PendingIntent ของแต่ละห้องทับกัน
        val requestCode = roomId?.hashCode() ?: 0
        val pendingIntent = PendingIntent.getActivity(
            this, requestCode, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notificationBuilder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info) // เปลี่ยนเป็นไอคอนแอปของคุณได้ เช่น R.drawable.ic_notification
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // สร้าง Notification Channel สำหรับ Android 8.0 (API 26) ขึ้นไป
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                channelName,
                NotificationManager.IMPORTANCE_HIGH
            )
            notificationManager.createNotificationChannel(channel)
        }

        // ใช้เวลาปัจจุบันเป็น ID เพื่อให้แจ้งเตือนแต่ละข้อความแยกใบกัน ไม่เด้งทับอันเก่า
        val notificationId = System.currentTimeMillis().toInt()
        notificationManager.notify(notificationId, notificationBuilder.build())
    }

    // ดึง uid ของผู้ใช้ที่ล็อกอินผ่าน Firebase Custom Token
    private fun getCurrentUserId(): String? {
        return FirebaseAuth.getInstance().currentUser?.uid
    }
}
