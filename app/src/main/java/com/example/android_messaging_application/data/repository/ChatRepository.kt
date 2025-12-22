package com.example.android_messaging_application.data.repository

import com.example.android_messaging_application.core.E2eeCrypto
import com.example.android_messaging_application.core.EcdhKeyStore
import com.example.android_messaging_application.data.model.ChatDto
import com.example.android_messaging_application.data.model.MessageDto
import com.example.android_messaging_application.data.model.UserDto
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.crypto.SecretKey

data class DecryptedMessage(
    val id: String,
    val senderId: String,
    val createdAt: Timestamp?,
    val text: String
)

class ChatRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {

    private val publicKeyCache = mutableMapOf<String, String>()
    private val aesKeyCache = mutableMapOf<String, SecretKey>()

    private suspend fun getPublicKeyBase64(uid: String): String {
        publicKeyCache[uid]?.let { return it }

        val doc = db.collection("users").document(uid).get().await()
        val pk = doc.getString("publicKey") ?: error("User $uid has no publicKey")

        publicKeyCache[uid] = pk
        return pk
    }

    private fun otherUidFromChatId(chatId: String, myUid: String): String {
        val parts = chatId.split("_", limit = 2)
        require(parts.size == 2) { "Invalid chatId: $chatId" }
        return if (parts[0] == myUid) parts[1] else parts[0]
    }

    private suspend fun getChatAesKey(chatId: String, myUid: String): SecretKey {
        val cacheKey = "$chatId|$myUid"
        aesKeyCache[cacheKey]?.let { return it }

        val otherUid = otherUidFromChatId(chatId, myUid)

        val myKp = EcdhKeyStore.getOrCreateKeyPair(myUid)
        val otherPubB64 = getPublicKeyBase64(otherUid)
        val otherPub = EcdhKeyStore.publicKeyFromBase64(otherPubB64)

        val aesKey = E2eeCrypto.deriveAesKey(
            myPrivateKey = myKp.private,
            otherPublicKey = otherPub,
            salt = chatId.toByteArray()
        )

        aesKeyCache[cacheKey] = aesKey
        return aesKey
    }

    suspend fun ensureMyPublicKeyPublished(myUid: String) {
        val kp = EcdhKeyStore.getOrCreateKeyPair(myUid)
        val pubB64 = EcdhKeyStore.publicKeyToBase64(kp.public)

        db.collection("users").document(myUid)
            .set(mapOf("publicKey" to pubB64), SetOptions.merge())
            .await()

        publicKeyCache[myUid] = pubB64
    }

    fun observeChats(myUid: String): Flow<List<Pair<String, ChatDto>>> = callbackFlow {
        val reg = db.collection("chats")
            .whereArrayContains("participants", myUid)
            .addSnapshotListener { snap, e ->
                if (e != null || snap == null) return@addSnapshotListener

                val chats = snap.documents.mapNotNull { doc ->
                    val dto = doc.toObject(ChatDto::class.java) ?: return@mapNotNull null
                    doc.id to dto
                }.sortedByDescending { it.second.lastMessageAt?.seconds ?: 0L }

                trySend(chats)
            }

        awaitClose { reg.remove() }
    }

    fun observeMessagesEncrypted(chatId: String): Flow<List<Pair<String, MessageDto>>> = callbackFlow {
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

    fun observeMessagesDecrypted(
        chatId: String,
        myUid: String
    ): Flow<List<DecryptedMessage>> = callbackFlow {

        val reg = db.collection("chats").document(chatId)
            .collection("messages")
            .orderBy("createdAt")
            .addSnapshotListener { snap, e ->
                if (e != null || snap == null) return@addSnapshotListener

                launch(Dispatchers.Default) {
                    val aesKey = runCatching { getChatAesKey(chatId, myUid) }.getOrNull()
                    if (aesKey == null) {
                        trySend(emptyList())
                        return@launch
                    }

                    val decrypted = snap.documents.mapNotNull { doc ->
                        val dto = doc.toObject(MessageDto::class.java) ?: return@mapNotNull null
                        val aad = "$chatId|${dto.senderId}".toByteArray()

                        val text = runCatching {
                            E2eeCrypto.decrypt(
                                ciphertextB64 = dto.ciphertext,
                                ivB64 = dto.iv,
                                key = aesKey,
                                aad = aad
                            )
                        }.getOrElse {
                            "Cannot decrypt"
                        }

                        DecryptedMessage(
                            id = doc.id,
                            senderId = dto.senderId,
                            createdAt = dto.createdAt,
                            text = text
                        )
                    }

                    trySend(decrypted)
                }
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

        val otherUid = otherUidFromChatId(chatId, senderUid)

        val myKp = EcdhKeyStore.getOrCreateKeyPair(senderUid)
        val otherPubB64 = getPublicKeyBase64(otherUid)
        val otherPub = EcdhKeyStore.publicKeyFromBase64(otherPubB64)

        val aesKey = E2eeCrypto.deriveAesKey(
            myPrivateKey = myKp.private,
            otherPublicKey = otherPub,
            salt = chatId.toByteArray()
        )

        val aad = "$chatId|$senderUid".toByteArray()
        val (ciphertextB64, ivB64) = E2eeCrypto.encrypt(text, aesKey, aad)

        val batch = db.batch()

        batch.set(
            msgRef,
            mapOf(
                "senderId" to senderUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "ciphertext" to ciphertextB64,
                "iv" to ivB64,
                "v" to 1
            )
        )

        batch.set(
            chatRef,
            mapOf(
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "lastMessagePreview" to "Encrypted message"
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