package com.example.android_messaging_application.data.repository

import com.example.android_messaging_application.data.model.ChatDto
import com.example.android_messaging_application.data.model.MessageDto
import com.example.android_messaging_application.data.model.UserDto
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ChatRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {
    fun observeChats(myUid: String): Flow<List<Pair<String, ChatDto>>> = callbackFlow {
        val reg = db.collection("chats")
            .whereArrayContains("participants", myUid)
            .addSnapshotListener { snap, e ->
                if (e != null || snap == null) return@addSnapshotListener

                val chats = snap.documents.mapNotNull { doc ->
                    val dto = doc.toObject(ChatDto::class.java) ?: return@mapNotNull null
                    doc.id to dto
                }
                    .sortedByDescending { it.second.lastMessageAt?.seconds ?: 0L }

                trySend(chats)
            }
        awaitClose { reg.remove() }
    }

    fun observeMessages(chatId: String): Flow<List<Pair<String, MessageDto>>> = callbackFlow {
        val reg = db.collection("chats").document(chatId)
            .collection("messages")
            .orderBy("createdAt")
            .addSnapshotListener { snap, e ->
                if (e != null || snap == null) return@addSnapshotListener

                val msgs = snap.documents.mapNotNull { doc ->
                    val dto = doc.toObject(MessageDto::class.java) ?: return@mapNotNull null
                    doc.id to dto
                }
                trySend(msgs)
            }
        awaitClose { reg.remove() }
    }

    suspend fun ensureChat(myUid: String, otherUid: String): String {
        val chatId = buildChatId(myUid, otherUid)
        val chatRef = db.collection("chats").document(chatId)

        chatRef.set(
            mapOf(
                "participants" to listOf(myUid, otherUid),
                "createdAt" to FieldValue.serverTimestamp(),
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "lastMessagePreview" to ""
            ),
            SetOptions.merge()
        ).await()

        return chatId
    }

    suspend fun sendMessage(chatId: String, senderUid: String, text: String) {
        val chatRef = db.collection("chats").document(chatId)
        val msgRef = chatRef.collection("messages").document()
        val preview = text.take(40)

        val batch = db.batch()

        batch.set(
            msgRef,
            mapOf(
                "senderId" to senderUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "text" to text
            )
        )

        batch.set(
            chatRef,
            mapOf(
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "lastMessagePreview" to preview
            ),
            SetOptions.merge()
        )

        batch.commit().await()
    }

    suspend fun findUserByEmail(email: String): UserDto? {
        val snap = db.collection("users")
            .whereEqualTo("email", email.trim())
            .limit(1)
            .get()
            .await()

        val doc = snap.documents.firstOrNull() ?: return null
        val dto = doc.toObject(UserDto::class.java) ?: return null
        return dto.copy(uid = doc.id)
    }

    private fun buildChatId(a: String, b: String): String =
        if (a < b) "${a}_$b" else "${b}_$a"
}