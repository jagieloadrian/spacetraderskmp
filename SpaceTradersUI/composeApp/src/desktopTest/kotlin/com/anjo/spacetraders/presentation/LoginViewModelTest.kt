package com.anjo.spacetraders.presentation

import com.anjo.spacetraders.api.jsonDefaults
import com.anjo.spacetraders.auth.AuthorizationCallback
import com.anjo.spacetraders.auth.OidcClient
import com.anjo.spacetraders.auth.PendingSignIn
import com.anjo.spacetraders.auth.Session
import com.anjo.spacetraders.auth.SignInBrowser
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class LoginViewModelTest : ViewModelTest() {
    private val opened = CompletableDeferred<Unit>()
    private val closed = CompletableDeferred<Unit>()
    private val browser =
        object : SignInBrowser {
            override val redirectUri = "http://app/callback"

            override suspend fun authorize(
                url: String,
                pending: PendingSignIn,
            ): AuthorizationCallback {
                opened.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    closed.complete(Unit)
                }
            }

            override fun takeReturned() = null
        }
    private val engine =
        MockEngine {
            val endpoints = """{"authorization_endpoint":"https://id/authorize","token_endpoint":"https://id/token"}"""
            respond(endpoints, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
    private val model = LoginViewModel(Session(OidcClient(HttpClient(engine) { jsonDefaults() }, "https://id", "client"), browser))

    @Test
    fun `should stop waiting for the browser when the player cancels`() =
        runTest {
            // given
            model.signIn()
            opened.await()

            // when
            model.cancel()

            // then
            closed.await()
            model.state.value shouldBe LoginState()
        }
}
