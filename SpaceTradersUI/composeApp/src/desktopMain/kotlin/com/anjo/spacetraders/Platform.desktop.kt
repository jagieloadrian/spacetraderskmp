package com.anjo.spacetraders

import androidx.navigation.NavController
import com.anjo.spacetraders.auth.AuthorizationCallback
import com.anjo.spacetraders.auth.PendingSignIn
import com.anjo.spacetraders.auth.SignInBrowser
import com.anjo.spacetraders.ui.tr
import com.sun.net.httpserver.HttpServer
import io.ktor.http.parseQueryString
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.util.Locale
import java.util.prefs.Preferences

private const val CALLBACK_PORT = 47823
private const val CALLBACK_PATH = "/callback"

actual val sameOriginUrl: String = "http://localhost:8080"

actual suspend fun bindHistory(navigation: NavController) = Unit

actual fun goBack(navigation: NavController) {
    navigation.popBackStack()
}

private val settings = Preferences.userRoot().node("com/anjo/spacetraders")

actual fun systemLanguage(): String = Locale.getDefault().language

actual fun announceLanguage(code: String) = Unit

actual fun prefersReducedMotion() = false

actual fun loadSetting(key: String): String? = settings.get(key, null)

actual fun saveSetting(
    key: String,
    value: String,
) = settings.put(key, value)

actual fun signInBrowser(): SignInBrowser = LoopbackBrowser { Desktop.getDesktop().browse(URI(it)) }

class LoopbackBrowser(
    private val port: Int = CALLBACK_PORT,
    private val open: (String) -> Unit,
) : SignInBrowser {
    override val redirectUri = "http://127.0.0.1:$port$CALLBACK_PATH"

    override suspend fun authorize(
        url: String,
        pending: PendingSignIn,
    ): AuthorizationCallback =
        withContext(Dispatchers.IO) {
            val received = CompletableDeferred<AuthorizationCallback>()
            val server = HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), port), 0)
            server.createContext(CALLBACK_PATH) { exchange ->
                val query = parseQueryString(exchange.requestURI.rawQuery.orEmpty())
                val isOwn = query["state"] == pending.state
                val text =
                    if (isOwn && query["code"] != null) {
                        tr("Signed in. You can close this tab and return to Space Traders.")
                    } else {
                        tr("The sign-in did not succeed. Return to Space Traders and try again.")
                    }
                val page = text.encodeToByteArray()
                exchange.responseHeaders.add("Content-Type", "text/plain; charset=utf-8")
                exchange.sendResponseHeaders(200, page.size.toLong())
                exchange.responseBody.use { it.write(page) }
                if (isOwn) {
                    received.complete(AuthorizationCallback(query["code"], query["state"], query["error"]))
                }
            }
            server.start()
            try {
                open(url)
                received.await()
            } finally {
                server.stop(0)
            }
        }

    override fun takeReturned(): Pair<AuthorizationCallback, PendingSignIn>? = null
}
