package com.example.android_messaging_application.data.repository

import com.example.android_messaging_application.data.model.UserDto
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class UserRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val cache = mutableMapOf<String, UserDto>()

    suspend fun getUser(uid: String): UserDto? {
        cache[uid]?.let { return it }

        val doc = db.collection("users").document(uid).get().await()
        val user = doc.toObject(UserDto::class.java)?.copy(uid = uid)
        if (user != null) {
            cache[uid] = user
        }
        return user
    }
}