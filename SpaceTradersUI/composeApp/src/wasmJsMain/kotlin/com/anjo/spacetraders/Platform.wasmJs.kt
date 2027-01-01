package com.anjo.spacetraders

import androidx.navigation.ExperimentalBrowserHistoryApi
import androidx.navigation.NavController
import androidx.navigation.bindToBrowserNavigation
import com.anjo.spacetraders.auth.AuthorizationCallback
import com.anjo.spacetraders.auth.PendingSignIn
import com.anjo.spacetraders.auth.SignInBrowser
import io.ktor.http.parseQueryString
import kotlinx.browser.document
import kotlinx.browser.localStorage
import kotlinx.browser.sessionStorage
import kotlinx.browser.window
import kotlinx.coroutines.awaitCancellation
import kotlinx.serialization.json.Json

private const val PENDING_KEY = "pending-sign-in"

actual val sameOriginUrl: String = window.location.origin

@OptIn(ExperimentalBrowserHistoryApi::class)
actual suspend fun bindHistory(navigation: NavController) = navigation.bindToBrowserNavigation { "" }

actual fun goBack(navigation: NavController) = window.history.back()

actual fun systemLanguage(): String = window.navigator.language.substringBefore('-')

actual fun announceLanguage(code: String) {
    document.documentElement?.setAttribute("lang", code)
}

actual fun prefersReducedMotion() = window.matchMedia("(prefers-reduced-motion: reduce)").matches

actual fun loadSetting(key: String): String? = localStorage.getItem(key)

actual fun saveSetting(
    key: String,
    value: String,
) = localStorage.setItem(key, value)

actual fun signInBrowser(): SignInBrowser = RedirectBrowser

private object RedirectBrowser : SignInBrowser {
    override val redirectUri = window.location.origin + window.location.pathname

    override suspend fun authorize(
        url: String,
        pending: PendingSignIn,
    ): AuthorizationCallback {
        sessionStorage.setItem(PENDING_KEY, Json.encodeToString(pending))
        window.location.assign(url)
        awaitCancellation()
    }

    @OptIn(ExperimentalWasmJsInterop::class)
    override fun takeReturned(): Pair<AuthorizationCallback, PendingSignIn>? {
        val query = parseQueryString(window.location.search.removePrefix("?"))
        val stored = sessionStorage.getItem(PENDING_KEY)
        if (stored == null || query["state"] == null) return null
        sessionStorage.removeItem(PENDING_KEY)
        window.history.replaceState(null, "", redirectUri)
        return AuthorizationCallback(query["code"], query["state"], query["error"]) to Json.decodeFromString(stored)
    }
}
