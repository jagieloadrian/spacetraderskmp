package com.anjo.spacetraders.auth

import com.anjo.spacetraders.LoopbackBrowser
import com.anjo.spacetraders.STATUS_JSON
import com.anjo.spacetraders.api.ApiException
import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.jsonDefaults
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldHaveMinLength
import io.kotest.matchers.string.shouldStartWith
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import java.net.ServerSocket
import java.net.URI
import java.security.MessageDigest
import java.util.Base64
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

private const val ISSUER = "https://id.example.com/application/o/spacetraders/"
private const val DISCOVERY =
    """{"authorization_endpoint":"https://id.example.com/authorize","token_endpoint":"https://id.example.com/token"}"""

class OidcClientTest {
    private val tokenRequests = mutableListOf<Parameters>()
    private var tokenResponse: MockRequestHandleScope.() -> HttpResponseData = { json(tokens("access-1")) }
    private var tokenDelay: suspend () -> Unit = {}
    private val engine =
        MockEngine { request ->
            if (request.url.encodedPath.endsWith("/.well-known/openid-configuration")) {
                json(DISCOVERY)
            } else {
                tokenRequests += (request.body as FormDataContent).formData
                tokenDelay()
                tokenResponse()
            }
        }
    private val client = OidcClient(HttpClient(engine) { jsonDefaults() }, ISSUER, "spacetraders")
    private val time = TestTimeSource()

    @Test
    fun `should send an S256 challenge when the authorization url is built`() =
        runTest {
            // given
            val pending = client.newSignIn()

            // when
            val url = Url(client.authorizationUrl(pending, "http://app/callback"))

            // then
            val digest = MessageDigest.getInstance("SHA-256").digest(pending.verifier.encodeToByteArray())
            url.toString() shouldStartWith "https://id.example.com/authorize?"
            url.parameters["code_challenge"] shouldBe Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
            url.parameters["code_challenge_method"] shouldBe "S256"
            url.parameters["state"] shouldBe pending.state
            url.parameters["redirect_uri"] shouldBe "http://app/callback"
            pending.verifier shouldHaveMinLength 43
        }

    @Test
    fun `should reject the code when the state does not match`() =
        runTest {
            // given
            val pending = PendingSignIn("expected", "verifier")

            // when
            shouldThrow<SignInException> {
                client.exchange(AuthorizationCallback("code", "forged"), pending, "http://app/callback")
            }

            // then
            tokenRequests shouldHaveSize 0
        }

    @Test
    fun `should send the token only after sign-in when an account is required`() =
        runTest {
            // given
            val session = Session(client, FakeBrowser(), time)
            session.accessToken() shouldBe null

            // when
            session.signIn()

            // then
            session.signedIn.value shouldBe true
            session.accessToken() shouldBe "access-1"
            tokenRequests.single()["code"] shouldBe "code"
        }

    @Test
    fun `should refresh the token when it is about to expire`() =
        runTest {
            // given
            val session = Session(client, FakeBrowser(), time)
            session.signIn()
            tokenResponse = { json(tokens("access-2")) }

            // when
            time += 5.minutes - 20.seconds

            // then
            session.accessToken() shouldBe "access-2"
            tokenRequests.last()["grant_type"] shouldBe "refresh_token"
            tokenRequests.last()["refresh_token"] shouldBe "refresh"
        }

    @Test
    fun `should sign out when the refresh is rejected`() =
        runTest {
            // given
            val session = Session(client, FakeBrowser(), time)
            session.signIn()
            tokenResponse = { respond("", HttpStatusCode.BadRequest) }

            // when
            time += 10.minutes

            // then
            session.accessToken() shouldBe null
            session.signedIn.value shouldBe false
        }

    @Test
    fun `should stay signed in when the identity provider is down for a moment`() =
        runTest {
            // given
            val session = Session(client, FakeBrowser(), time)
            session.signIn()
            tokenResponse = { respond("", HttpStatusCode.ServiceUnavailable) }
            time += 10.minutes

            // when
            shouldThrow<Exception> { session.accessToken() }

            // then
            session.signedIn.value shouldBe true
            tokenResponse = { json(tokens("access-2")) }
            session.accessToken() shouldBe "access-2"
        }

    @Test
    fun `should keep the new refresh token when the screen closes during the refresh`() =
        runTest {
            // given
            val session = Session(client, FakeBrowser(), time)
            session.signIn()
            val asked = CompletableDeferred<Unit>()
            val answer = CompletableDeferred<Unit>()
            tokenDelay = {
                asked.complete(Unit)
                answer.await()
            }
            tokenResponse = { json(tokens("access-2")) }
            time += 10.minutes

            // when
            val screen = launch { session.accessToken() }
            asked.await()
            screen.cancel()
            answer.complete(Unit)
            screen.join()

            // then
            tokenDelay = {}
            tokenResponse = { json(tokens("access-3")) }
            session.accessToken() shouldBe "access-2"
        }

    @Test
    fun `should sign out when the provider refuses the refresh for good`() =
        runTest {
            for (refusal in listOf(HttpStatusCode.Forbidden, HttpStatusCode.NotFound)) {
                // given
                val session = Session(client, FakeBrowser(), time)
                tokenResponse = { json(tokens("access-1")) }
                session.signIn()
                tokenResponse = { respond("", refusal) }

                // when
                time += 10.minutes

                // then
                session.accessToken() shouldBe null
                session.signedIn.value shouldBe false
            }
        }

    @Test
    fun `should refresh and ask again when the service refuses a token that looks valid`() =
        runTest {
            // given
            val session = Session(client, FakeBrowser(), time)
            session.signIn()
            tokenResponse = { json(tokens("access-2")) }

            // when
            api(session) { it == "Bearer access-2" }.status().version shouldBe "v2.3.0"

            // then
            session.signedIn.value shouldBe true
        }

    @Test
    fun `should sign out when the service refuses the new token too`() =
        runTest {
            // given
            val session = Session(client, FakeBrowser(), time)
            session.signIn()
            tokenResponse = { json(tokens("access-2")) }

            // when
            shouldThrow<ApiException> { api(session) { false }.status() }

            // then
            session.signedIn.value shouldBe false
        }

    private fun api(
        session: Session,
        accepts: (String?) -> Boolean,
    ): GameApi {
        val service =
            MockEngine { request ->
                if (accepts(request.headers["Authorization"])) json(STATUS_JSON) else respond("", HttpStatusCode.Unauthorized)
            }
        return GameApi(HttpClient(service) { jsonDefaults() }, "http://backend", session)
    }

    @Test
    fun `should stay signed out when a refresh ends after the sign-out`() =
        runTest {
            // given
            val session = Session(client, FakeBrowser(), time)
            session.signIn()
            val asked = CompletableDeferred<Unit>()
            val answer = CompletableDeferred<Unit>()
            tokenDelay = {
                asked.complete(Unit)
                answer.await()
            }
            time += 10.minutes
            val request = launch { session.accessToken() }
            asked.await()

            // when
            session.signOut()
            answer.complete(Unit)
            request.join()

            // then
            session.signedIn.value shouldBe false
            session.accessToken() shouldBe null
        }

    @Test
    fun `should tell the truth in the browser when the sign-in was refused`() =
        runTest {
            // given
            val port = ServerSocket(0).use { it.localPort }
            val opened = CompletableDeferred<String>()
            val browser = LoopbackBrowser(port) { opened.complete(it) }
            val page = CompletableDeferred<String>()

            // when
            withContext(Dispatchers.IO) {
                launch {
                    opened.await()
                    page.complete(
                        URI("${browser.redirectUri}?state=state&error=access_denied")
                            .toURL()
                            .openStream()
                            .bufferedReader()
                            .readText(),
                    )
                }
                browser.authorize("https://id.example.com/authorize", PendingSignIn("state", "verifier"))
            }

            // then
            page.await() shouldBe "The sign-in did not succeed. Return to Space Traders and try again."
        }

    @Test
    fun `should sign in without a token when no issuer is configured`() =
        runTest {
            // given
            val session = Session(null, FakeBrowser(), time)

            // when
            session.signIn()

            // then
            session.signedIn.value shouldBe true
            session.accessToken() shouldBe null
        }

    @Test
    fun `should ignore a forged callback when the desktop waits for the browser`() =
        runTest {
            // given
            val port = ServerSocket(0).use { it.localPort }
            val pending = PendingSignIn("state", "verifier")
            val opened = CompletableDeferred<String>()
            val browser = LoopbackBrowser(port) { opened.complete(it) }

            // when
            val callback =
                withContext(Dispatchers.IO) {
                    launch {
                        opened.await()
                        for ((state, code) in listOf("forged" to "bad", "state" to "good")) {
                            URI("${browser.redirectUri}?state=$state&code=$code").toURL().openStream().close()
                        }
                    }
                    browser.authorize("https://id.example.com/authorize", pending)
                }

            // then
            callback shouldBe AuthorizationCallback("good", "state")
        }

    private class FakeBrowser : SignInBrowser {
        override val redirectUri = "http://app/callback"

        override suspend fun authorize(
            url: String,
            pending: PendingSignIn,
        ) = AuthorizationCallback("code", pending.state)

        override fun takeReturned() = null
    }
}

private fun tokens(access: String) = """{"access_token":"$access","refresh_token":"refresh","expires_in":300,"token_type":"Bearer"}"""

private fun MockRequestHandleScope.json(body: String) =
    respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
