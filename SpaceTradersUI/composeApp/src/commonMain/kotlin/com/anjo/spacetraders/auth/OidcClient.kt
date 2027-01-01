package com.anjo.spacetraders.auth

import com.anjo.spacetraders.ui.tr
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.http.isSuccess
import io.ktor.http.parameters
import io.ktor.util.Digest
import io.ktor.util.generateNonceSuspend
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.io.encoding.Base64

private val CLIENT_ERRORS = 400..499
private val TEMPORARY_ERRORS = setOf(HttpStatusCode.RequestTimeout, HttpStatusCode.TooManyRequests)

@Serializable
data class PendingSignIn(
    val state: String,
    val verifier: String,
)

@Serializable
data class Tokens(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresInSeconds: Long = 300,
)

@Serializable
private data class Discovery(
    @SerialName("authorization_endpoint") val authorizationEndpoint: String,
    @SerialName("token_endpoint") val tokenEndpoint: String,
)

class SignInException(
    message: String,
) : Exception(message)

class ProviderUnavailableException(
    message: String,
) : Exception(message)

class OidcClient(
    private val http: HttpClient,
    private val issuer: String,
    private val clientId: String,
) {
    private var discovery: Discovery? = null

    suspend fun newSignIn() = PendingSignIn(state = generateNonceSuspend(), verifier = generateNonceSuspend() + generateNonceSuspend())

    suspend fun authorizationUrl(
        pending: PendingSignIn,
        redirectUri: String,
    ): String =
        URLBuilder(discover().authorizationEndpoint)
            .apply {
                parameters.append("response_type", "code")
                parameters.append("client_id", clientId)
                parameters.append("redirect_uri", redirectUri)
                parameters.append("scope", "openid profile offline_access")
                parameters.append("state", pending.state)
                parameters.append("code_challenge", challenge(pending.verifier))
                parameters.append("code_challenge_method", "S256")
            }.buildString()

    suspend fun exchange(
        callback: AuthorizationCallback,
        pending: PendingSignIn,
        redirectUri: String,
    ): Tokens {
        if (callback.state != pending.state) throw SignInException(tr("The sign-in response does not match this window"))
        val code = callback.code ?: throw SignInException(callback.error ?: tr("The identity provider returned no code"))
        return requestTokens(
            "grant_type" to "authorization_code",
            "code" to code,
            "redirect_uri" to redirectUri,
            "code_verifier" to pending.verifier,
        )
    }

    suspend fun refresh(refreshToken: String): Tokens =
        requestTokens("grant_type" to "refresh_token", "refresh_token" to refreshToken)
            .let { it.copy(refreshToken = it.refreshToken ?: refreshToken) }

    private suspend fun requestTokens(vararg fields: Pair<String, String>): Tokens {
        val response =
            http.submitForm(
                discover().tokenEndpoint,
                parameters {
                    append("client_id", clientId)
                    fields.forEach { (name, value) -> append(name, value) }
                },
            )
        if (!response.status.isSuccess()) throw refusal(response.status)
        return response.body()
    }

    private suspend fun discover(): Discovery =
        discovery ?: http
            .get("${issuer.trimEnd('/')}/.well-known/openid-configuration")
            .also { if (!it.status.isSuccess()) throw refusal(it.status) }
            .body<Discovery>()
            .also { discovery = it }

    private fun refusal(status: HttpStatusCode) =
        if (status.value in CLIENT_ERRORS && status !in TEMPORARY_ERRORS) {
            SignInException(tr("The identity provider rejected the sign-in"))
        } else {
            ProviderUnavailableException(tr("The identity provider is not available"))
        }

    private suspend fun challenge(verifier: String): String {
        val digest = Digest("SHA-256")
        digest += verifier.encodeToByteArray()
        return Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(digest.build())
    }
}
