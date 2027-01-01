package com.anjo.spacetraders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.anjo.spacetraders.auth.Session
import com.anjo.spacetraders.presentation.LoginScreen
import com.anjo.spacetraders.presentation.LoginViewModel
import com.anjo.spacetraders.presentation.SplashScreen
import com.anjo.spacetraders.ui.SpaceBackdrop
import com.anjo.spacetraders.ui.SpaceTradersTheme
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Serializable
data object SplashRoute

@Serializable
data object LoginRoute

@Serializable
data object MainRoute

@Composable
fun App(session: Session = koinInject()) {
    SpaceTradersTheme {
        SpaceBackdrop {
            val navigation = rememberNavController()
            val signedIn by session.signedIn.collectAsStateWithLifecycle()
            val login = koinViewModel<LoginViewModel>()

            LaunchedEffect(Unit) { login.resume() }
            NavHost(navigation, startDestination = SplashRoute) {
                composable<SplashRoute> {
                    SplashScreen(
                        onFinished = {
                            navigation.navigate(LoginRoute) {
                                popUpTo(SplashRoute) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable<LoginRoute> {
                    val state by login.state.collectAsStateWithLifecycle()
                    LaunchedEffect(signedIn) {
                        if (signedIn) navigation.navigate(MainRoute) { popUpTo(LoginRoute) { inclusive = true } }
                    }
                    LoginScreen(state, login.requiresAccount, login::signIn, login::cancel)
                }
                composable<MainRoute> {
                    LaunchedEffect(signedIn) {
                        if (!signedIn) navigation.navigate(LoginRoute) { popUpTo(MainRoute) { inclusive = true } }
                    }
                    MainNavigation()
                }
            }
        }
    }
}
