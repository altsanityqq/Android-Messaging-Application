package com.example.android_messaging_application.data.model

import com.google.firebase.Timestamp

data class MessageDto(
    val senderId: String = "",
    val createdAt: Timestamp? = null,
    val ciphertext: String = "",
    val iv: String = "",
    val v: Int = 1
)