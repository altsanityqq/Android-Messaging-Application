package com.example.android_messaging_application.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.android_messaging_application.ui.screens.AuthScreen
import com.example.android_messaging_application.ui.screens.SplashScreen

@Composable
fun NavGraph(
    modifier: Modifier = Modifier,
    navController: NavHostController,
) {
    NavHost(
        modifier = modifier,
        navController = navController,
        startDestination = "splash"
    ) {
        composable("splash") {
            SplashScreen(
                onNavigateToAuth = {
                    navController.navigate("auth")
                },
                onNavigateToChats = {
                    // TODO
                }
            )
        }
        composable("auth") {
            AuthScreen(
                onAuthorized = {
                    // TODO()
                }
            )
        }

    }
}