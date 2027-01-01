package com.anjo.spacetraders.auth

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private val EXPIRY_MARGIN = 30.seconds

data class AuthorizationCallback(
    val code: String?,
    val state: String?,
    val error: String? = null,
)

interface SignInBrowser {
    val redirectUri: String

    suspend fun authorize(
        url: String,
        pending: PendingSignIn,
    ): AuthorizationCallback

    fun takeReturned(): Pair<AuthorizationCallback, PendingSignIn>?
}

class Session(
    private val oidc: OidcClient?,
    private val browser: SignInBrowser,
    private val timeSource: TimeSource = TimeSource.Monotonic,
) {
    private val lock = Mutex()
    private var tokens: Tokens? = null
    private var expiresAt: TimeMark = timeSource.markNow()
    private val mutableSignedIn = MutableStateFlow(false)

    val requiresAccount = oidc != null
    val signedIn: StateFlow<Boolean> = mutableSignedIn.asStateFlow()

    suspend fun resume() {
        val client = oidc ?: return
        val (callback, pending) = browser.takeReturned() ?: return
        store(client.exchange(callback, pending, browser.redirectUri))
    }

    suspend fun signIn() {
        if (oidc != null) {
            val pending = oidc.newSignIn()
            val callback = browser.authorize(oidc.authorizationUrl(pending, browser.redirectUri), pending)
            store(oidc.exchange(callback, pending, browser.redirectUri))
        }
        mutableSignedIn.value = true
    }

    fun signOut() {
        tokens = null
        mutableSignedIn.value = false
    }

    suspend fun accessToken(): String? =
        lock.withLock {
            val current = tokens ?: return null
            if (expiresAt.hasNotPassedNow()) return current.accessToken
            refresh(current)
            tokens?.accessToken
        }

    suspend fun renewedToken(refused: String): String? =
        lock.withLock {
            tokens?.takeIf { it.accessToken == refused }?.let { refresh(it) }
            tokens?.accessToken?.takeIf { it != refused }
        }

    private suspend fun refresh(current: Tokens) {
        val refreshToken = current.refreshToken
        if (oidc == null || refreshToken == null) return signOut()
        try {
            withContext(NonCancellable) {
                val received = oidc.refresh(refreshToken)
                if (tokens === current) store(received)
            }
        } catch (_: SignInException) {
            if (tokens === current) signOut()
        }
    }

    private fun store(received: Tokens) {
        tokens = received
        expiresAt = timeSource.markNow() + received.expiresInSeconds.seconds - EXPIRY_MARGIN
        mutableSignedIn.value = true
    }
}
