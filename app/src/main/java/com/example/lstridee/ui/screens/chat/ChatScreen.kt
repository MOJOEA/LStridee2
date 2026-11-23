package com.example.lstridee.ui.screens.chat

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.lstridee.AppRouter
import com.example.lstridee.data.model.ChatSessionManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import com.example.lstridee.AppRoute

import com.example.lstridee.data.api.SecureRetrofitClient
import com.example.lstridee.data.model.NetworkMessageRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MessageUiModel(
    val id: String,
    val senderId: String,
    val text: String
)

// คลาส: จัดการข้อมูลและการทำงานของห้องแชท
class ChatManager(
    private val chatId: String,
    private val currentUserId: String,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val messagesRef = db.collection("chats")
        .document(chatId)
        .collection("messages")

    private var listener: ListenerRegistration? = null

    private fun DocumentSnapshot.toMessage() = MessageUiModel(
        id = id,
        senderId = getString("senderId") ?: "",
        text = getString("text") ?: ""
    )

    // ฟังก์ชัน: รับข้อความแบบเรียลไทม์
    fun listenMessages(
        onUpdate: (List<MessageUiModel>, DocumentSnapshot?) -> Unit,
        onError: (Exception) -> Unit
    ) {
        listener?.remove()

        listener = messagesRef
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(25)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }

                snapshot?.let {
                    onUpdate(
                        it.documents.map { doc -> doc.toMessage() },
                        it.documents.firstOrNull()
                    )
                }
            }
    }

    // ฟังก์ชัน: โหลดข้อความย้อนหลัง
    suspend fun loadOlderMessages(
        oldestDocument: DocumentSnapshot
    ): List<MessageUiModel> {
        return messagesRef
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .startAfter(oldestDocument)
            .limit(25)
            .get()
            .await()
            .documents
            .reversed()
            .map { doc -> doc.toMessage() }
    }


    // ฟังก์ชัน: ส่งข้อความ
    fun sendMessage(text: String, onError: (Exception) -> Unit) {
        android.util.Log.d("SEND_MSG", "เริ่มส่งข้อความ: chatId=$chatId, text=$text")
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val response = SecureRetrofitClient.messagePrivateApi.message(
                    chatId = chatId,
                    request = NetworkMessageRequest(text = text)
                )
                if (response.isSuccessful) {
                    android.util.Log.d("SEND_MSG", "ส่งสำเร็จ Code: ${response.code()}")
                } else {
                    val errorMsg = response.errorBody()?.string()
                    android.util.Log.e("SEND_MSG", "API ตอบกลับ Error Code: ${response.code()}, Body: $errorMsg")
                    withContext(Dispatchers.Main) {
                        onError(Exception("Error: ${response.code()}"))
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("SEND_MSG", "เกิด Exception: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    onError(e)
                }
            }
        }
    }



    // ฟังก์ชัน: ยกเลิกการรับข้อความ
    fun removeListener() {
        listener?.remove()
        listener = null
    }
}

// ฟังก์ชัน: แสดงหน้าจอแชท
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatTestScreen(chatId: String) {
    val lifecycleOwner = LocalLifecycleOwner.current

    // ส่วนที่เพิ่มเข้ามา: บอกระบบแจ้งเตือนว่าตอนนี้กำลังเปิดห้องแชทไหนอยู่ (กันแบนเนอร์เด้งบังจอ)
    DisposableEffect(lifecycleOwner, chatId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    ChatSessionManager.currentActiveRoomId = chatId
                }
                Lifecycle.Event.ON_PAUSE -> {
                    if (ChatSessionManager.currentActiveRoomId == chatId) {
                        ChatSessionManager.currentActiveRoomId = null
                    }
                }
                else -> {}
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (ChatSessionManager.currentActiveRoomId == chatId) {
                ChatSessionManager.currentActiveRoomId = null
            }
        }
    }
    val currentUserId = FirebaseAuth.getInstance().currentUser?.uid ?: return
    val manager = remember(chatId, currentUserId) {
        ChatManager(chatId, currentUserId)
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var displayedMessages by remember { mutableStateOf(listOf<MessageUiModel>()) }
    var oldestDocument by remember { mutableStateOf<DocumentSnapshot?>(null) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var isReachedEnd by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }

    // รับข้อความแบบเรียลไทม์
    DisposableEffect(manager) {
        manager.listenMessages(
            onUpdate = { messages, oldest ->
                val olderMessages = displayedMessages
                    .take((displayedMessages.size - messages.size).coerceAtLeast(0))

                val previousSize = displayedMessages.size
                displayedMessages = olderMessages + messages

                if (oldestDocument == null) oldestDocument = oldest

                if (previousSize == 0 && displayedMessages.isNotEmpty()) {
                    // การเลื่อนไปข้อความล่าสุดจัดการด้วย LaunchedEffect
                }
            },
            onError = {}
        )

        onDispose {
            manager.removeListener()
        }
    }

    // เลื่อนไปข้อความล่าสุด
    LaunchedEffect(displayedMessages.size) {
        if (displayedMessages.isNotEmpty() && !isLoadingMore) {
            listState.animateScrollToItem(displayedMessages.lastIndex)
        }
    }

    // ฟังก์ชัน: ตรวจสอบและโหลดข้อความย้อนหลัง
    LaunchedEffect(
        listState.firstVisibleItemIndex,
        isLoadingMore,
        isReachedEnd,
        oldestDocument
    ) {
        val isAtTop = listState.firstVisibleItemIndex == 0

        if (isAtTop && !isLoadingMore && !isReachedEnd && oldestDocument != null) {
            isLoadingMore = true

            try {
                val olderMessages = manager.loadOlderMessages(oldestDocument!!)

                if (olderMessages.isEmpty()) {
                    isReachedEnd = true
                } else {
                    val previousIndex = listState.firstVisibleItemIndex
                    val previousOffset = listState.firstVisibleItemScrollOffset

                    displayedMessages = olderMessages + displayedMessages
                    oldestDocument = null

                    listState.scrollToItem(
                        previousIndex + olderMessages.size,
                        previousOffset
                    )
                }
            } catch (_: Exception) {
                // โหลดข้อความย้อนหลังไม่สำเร็จ
            } finally {
                isLoadingMore = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ห้องแชททดสอบ: ${chatId.take(6)}...") },
                navigationIcon = {
                    TextButton(
                        onClick = {
                            AppRouter.navigateTo(
                                route = AppRoute.Home,
                                popUpTo = AppRoute.Chat(chatId)
                            )
                        }
                    ) {
                        Text("กลับ")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isLoadingMore) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                items(displayedMessages, key = { it.id }) { message ->
                    val isMe = message.senderId == currentUserId

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
                    ) {
                        Text(
                            text = if (isMe) {
                                "คุณ (${message.senderId.take(5)})"
                            } else {
                                "ผู้ส่ง (${message.senderId.take(5)})"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isMe) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                            modifier = Modifier.padding(
                                horizontal = 4.dp,
                                vertical = 2.dp
                            )
                        )

                        Surface(
                            shape = if (isMe) {
                                RoundedCornerShape(16.dp, 16.dp, 0.dp, 16.dp)
                            } else {
                                RoundedCornerShape(16.dp, 16.dp, 16.dp, 0.dp)
                            },
                            color = if (isMe) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (isMe) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        ) {
                            Text(
                                text = message.text,
                                fontSize = 15.sp,
                                modifier = Modifier.padding(
                                    horizontal = 14.dp,
                                    vertical = 10.dp
                                )
                            )
                        }
                    }
                }
            }

            // ส่วนส่งข้อความ
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("พิมพ์ข้อความ...") },
                    shape = RoundedCornerShape(24.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = {
                        val text = inputText.trim()

                        if (text.isNotEmpty()) {
                            inputText = ""
                            manager.sendMessage(text) {}
                        }
                    },
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text("ส่ง")
                }
            }
        }
    }}