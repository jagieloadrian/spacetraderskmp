package com.anjo.spacetraders.api

import com.anjo.spacetraders.auth.Session
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.appendPathSegments
import io.ktor.http.isSuccess
import io.ktor.http.takeFrom
import io.ktor.serialization.ContentConvertException
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

class ApiException(
    message: String,
    val status: Int? = null,
    val gameErrorCode: Int? = null,
) : Exception(message)

fun HttpClientConfig<*>.jsonDefaults() {
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                explicitNulls = false
            },
        )
    }
}

class GameApi(
    private val http: HttpClient,
    private val baseUrl: String,
    private val session: Session,
) {
    suspend fun status(): ServerStatus = call(HttpMethod.Get, "status")

    suspend fun myAgent(): Agent = call(HttpMethod.Get, "agents", "me")

    private suspend inline fun <reified T> call(
        method: HttpMethod,
        vararg path: String,
        noinline configure: HttpRequestBuilder.() -> Unit = {},
    ): T {
        val response = send(method, path.toList(), configure)
        return try {
            response.body()
        } catch (_: ContentConvertException) {
            throw unexpectedResponse(response)
        } catch (_: NoTransformationFoundException) {
            throw unexpectedResponse(response)
        }
    }

    private fun unexpectedResponse(response: HttpResponse) =
        ApiException("The server sent an unexpected response", response.status.value)

    private suspend fun send(
        method: HttpMethod,
        path: List<String>,
        configure: HttpRequestBuilder.() -> Unit,
    ): HttpResponse {
        val response =
            try {
                val token = session.accessToken()
                http.request {
                    this.method = method
                    url {
                        takeFrom(baseUrl)
                        appendPathSegments(listOf("api") + path)
                    }
                    token?.let(::bearerAuth)
                    configure()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                throw ApiException("No connection to the server")
            }
        if (response.status.isSuccess()) return response
        if (response.status == HttpStatusCode.Unauthorized) session.signOut()
        throw response.toException()
    }

    private suspend fun HttpResponse.toException(): ApiException {
        val error =
            try {
                body<ApiError>()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ApiError("The server answered with status ${status.value}", status.value)
            }
        return ApiException(error.errorMessage, status.value, error.gameErrorCode)
    }
}
