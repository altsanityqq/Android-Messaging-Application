package com.example.android_messaging_application.data.model

import com.google.firebase.Timestamp

data class ChatDto(
    val participants: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val lastMessageAt: Timestamp? = null,
    val lastMessagePreview: String? = null
)