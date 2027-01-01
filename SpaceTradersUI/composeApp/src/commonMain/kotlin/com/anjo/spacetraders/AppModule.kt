package com.anjo.spacetraders

import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.jsonDefaults
import com.anjo.spacetraders.auth.OidcClient
import com.anjo.spacetraders.auth.Session
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Module
import org.koin.core.annotation.Single
import org.koin.core.context.startKoin
import org.koin.plugin.module.dsl.module
import kotlin.time.Duration.Companion.minutes

private val REQUEST_TIMEOUT = 2.minutes

@Module
@ComponentScan("com.anjo.spacetraders.presentation")
class AppModule {
    @Single
    fun http(): HttpClient =
        HttpClient {
            jsonDefaults()
            install(HttpTimeout) { requestTimeoutMillis = REQUEST_TIMEOUT.inWholeMilliseconds }
        }

    @Single
    fun session(http: HttpClient): Session =
        Session(
            BuildKonfig.oidcIssuer
                .takeIf { it.isNotBlank() }
                ?.let { OidcClient(http, it, BuildKonfig.oidcClientId) },
            signInBrowser(),
        )

    @Single
    fun api(
        http: HttpClient,
        session: Session,
    ): GameApi = GameApi(http, BuildKonfig.backendUrl.ifBlank { sameOriginUrl }, session)
}

fun startServices() {
    startKoin { module<AppModule>() }
}
