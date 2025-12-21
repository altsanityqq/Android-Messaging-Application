package com.example.android_messaging_application.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.example.android_messaging_application.ui.screens.AuthScreen
import com.example.android_messaging_application.ui.screens.ChatsScreen
import com.example.android_messaging_application.ui.screens.OpenedChatScreen
import com.example.android_messaging_application.ui.screens.SplashScreen

@Composable
fun NavGraph(
    modifier: Modifier = Modifier,
    navController: NavHostController,
) {
    NavHost(
        modifier = modifier,
        navController = navController,
        startDestination = Route.Splash
    ) {
        composable<Route.Splash> {
            SplashScreen(
                onNavigateToAuth = {
                    navController.navigate(Route.Auth)
                },
                onNavigateToChats = {
                    navController.navigate(Route.Chats)
                }
            )
        }
        composable<Route.Auth> {
            AuthScreen(
                onAuthorized = {
                    navController.navigate(Route.Chats)
                }
            )
        }

        composable<Route.Chats> {
            ChatsScreen(
                onOpenChat = { chatId ->
                    navController.navigate(Route.OpenedChat(chatId))
                }
            )
        }

        composable<Route.OpenedChat> { backStackEntry ->
            val route = backStackEntry.toRoute<Route.OpenedChat>()

            OpenedChatScreen(
                chatId = route.chatId
            )
        }
    }
}