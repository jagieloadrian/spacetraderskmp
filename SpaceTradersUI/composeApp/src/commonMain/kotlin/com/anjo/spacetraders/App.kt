package com.anjo.spacetraders

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.jsonDefaults
import com.anjo.spacetraders.auth.OidcClient
import com.anjo.spacetraders.auth.Session
import com.anjo.spacetraders.presentation.HomeScreen
import com.anjo.spacetraders.presentation.HomeViewModel
import com.anjo.spacetraders.presentation.LoginScreen
import com.anjo.spacetraders.presentation.LoginViewModel
import com.anjo.spacetraders.presentation.SplashScreen
import com.anjo.spacetraders.ui.SpaceTradersTheme
import io.ktor.client.HttpClient
import kotlinx.serialization.Serializable

@Serializable
data object SplashRoute

@Serializable
data object LoginRoute

@Serializable
data object MainRoute

class AppServices(
    val session: Session,
    val api: GameApi,
)

fun createServices(): AppServices {
    val http = HttpClient { jsonDefaults() }
    val oidc =
        BuildKonfig.oidcIssuer
            .takeIf { it.isNotBlank() }
            ?.let { OidcClient(http, it, BuildKonfig.oidcClientId) }
    val session = Session(oidc, signInBrowser())
    return AppServices(session, GameApi(http, BuildKonfig.backendUrl.ifBlank { sameOriginUrl }, session))
}

@Composable
fun App(services: AppServices = remember { createServices() }) {
    SpaceTradersTheme {
        Surface(Modifier.fillMaxSize()) {
            val navigation = rememberNavController()
            val signedIn by services.session.signedIn.collectAsState()
            val login = viewModel { LoginViewModel(services.session) }

            LaunchedEffect(Unit) { login.resume() }
            NavHost(navigation, startDestination = SplashRoute) {
                composable<SplashRoute> {
                    SplashScreen(
                        onFinished = {
                            navigation.navigate(LoginRoute) { popUpTo(SplashRoute) { inclusive = true } }
                        },
                    )
                }
                composable<LoginRoute> {
                    val state by login.state.collectAsState()
                    LaunchedEffect(signedIn) {
                        if (signedIn) navigation.navigate(MainRoute) { popUpTo(LoginRoute) { inclusive = true } }
                    }
                    LoginScreen(state, login.requiresAccount, login::signIn)
                }
                composable<MainRoute> {
                    LaunchedEffect(signedIn) {
                        if (!signedIn) navigation.navigate(LoginRoute) { popUpTo(MainRoute) { inclusive = true } }
                    }
                    MainContent(services.api)
                }
            }
        }
    }
}

@Composable
private fun MainContent(api: GameApi) {
    val home = viewModel { HomeViewModel(api) }
    val status by home.status.collectAsState()
    LaunchedEffect(Unit) { home.refresh() }
    HomeScreen(status, home::refresh)
}
