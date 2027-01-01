package com.anjo.spacetraders

import com.anjo.spacetraders.api.GameApi
import com.anjo.spacetraders.api.Meta
import com.anjo.spacetraders.api.Page
import com.anjo.spacetraders.api.jsonDefaults
import com.anjo.spacetraders.auth.AuthorizationCallback
import com.anjo.spacetraders.auth.PendingSignIn
import com.anjo.spacetraders.auth.Session
import com.anjo.spacetraders.auth.SignInBrowser
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.serialization.json.Json
import java.util.concurrent.CopyOnWriteArrayList

const val STATUS_JSON =
    """{"status":"Online","version":"v2.3.0","resetDate":"2026-12-27","serverResets":{"next":"2027-01-03T13:00:00.000Z","frequency":"weekly"}}"""

data class RecordedRequest(
    val method: String,
    val path: String,
    val query: String,
    val body: String,
    val authorization: String?,
)

class AppServices(
    val session: Session,
    val api: GameApi,
)

class FakeBackend {
    val requests = CopyOnWriteArrayList<RecordedRequest>()
    private val responses = mutableMapOf<String, Pair<HttpStatusCode, String>>()

    fun on(
        route: String,
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
    ) = apply { responses[route] = status to body }

    fun fail(
        route: String,
        status: Int,
        message: String,
    ) = on(route, """{"error":"$status","message":"$message","details":[]}""", HttpStatusCode.fromValue(status))

    fun services(): AppServices {
        val engine =
            MockEngine { request ->
                val path = request.url.encodedPath
                requests +=
                    RecordedRequest(
                        request.method.value,
                        path,
                        request.url.encodedQuery,
                        request.body.toByteArray().decodeToString(),
                        request.headers[HttpHeaders.Authorization],
                    )
                val (status, body) =
                    responses["${request.method.value} $path"]
                        ?: (HttpStatusCode.NotFound to """{"error":"404","message":"No stub for $path","details":[]}""")
                respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        val session = Session(null, UnusedBrowser)
        return AppServices(session, GameApi(HttpClient(engine) { jsonDefaults() }, "http://backend", session))
    }
}

private object UnusedBrowser : SignInBrowser {
    override val redirectUri = ""

    override suspend fun authorize(
        url: String,
        pending: PendingSignIn,
    ): AuthorizationCallback = error("The local mode does not open a browser")

    override fun takeReturned() = null
}

inline fun <reified T> FakeBackend.on(
    route: String,
    body: T,
) = on(route, Json.encodeToString(body))

fun <T> pageOf(vararg items: T) = Page(items.toList(), Meta(items.size, 1, 20))
