package com.example.android_messaging_application.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed class Route {

    @Serializable
    data object Splash : Route()

    @Serializable
    data object Auth : Route()

    @Serializable
    data object Chats : Route()

    @Serializable
    data class OpenedChat(val chatId: String) : Route()
}