package com.anjo.spacetraders.api

import com.anjo.spacetraders.auth.Session
import com.anjo.spacetraders.ui.tr
import com.anjo.spacetraders.ui.trGame
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.http.takeFrom
import io.ktor.serialization.ContentConvertException
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

class ApiException(
    message: String,
    val status: Int? = null,
) : Exception(message)

fun HttpClientConfig<*>.jsonDefaults() {
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                explicitNulls = false
                coerceInputValues = true
            },
        )
    }
}

class GameApi(
    private val http: HttpClient,
    private val baseUrl: String,
    private val session: Session,
) {
    private val mutableChanges = MutableStateFlow(0)

    val changes: StateFlow<Int> = mutableChanges.asStateFlow()

    suspend fun status(): ServerStatus = call(HttpMethod.Get, "status")

    suspend fun myAgent(): Agent = call(HttpMethod.Get, "agents", "me")

    suspend fun factions(): List<Faction> = allPages("factions")

    suspend fun accountToken(): AccountTokenState = call(HttpMethod.Get, "account-token")

    suspend fun saveAccountToken(token: String) = execute(HttpMethod.Put, "account-token") { json(AccountTokenRequest(token)) }

    suspend fun register(request: RegisterRequest) = execute(HttpMethod.Post, "register") { json(request) }

    suspend fun contracts(): List<Contract> = allPages("contracts")

    suspend fun acceptContract(id: String): Contract = call(HttpMethod.Post, "contracts", id, "accept")

    suspend fun fulfillContract(id: String): Contract = call(HttpMethod.Post, "contracts", id, "fulfill")

    suspend fun deliver(
        contractId: String,
        request: ShipCargoRequest,
    ): Contract = call(HttpMethod.Post, "contracts", contractId, "deliver-cargo") { json(request) }

    suspend fun ships(): List<Ship> = allPages("fleet")

    suspend fun ship(symbol: String): Ship = call(HttpMethod.Get, "fleet", symbol)

    suspend fun buyShip(request: PurchaseShipRequest) = execute(HttpMethod.Post, "fleet") { json(request) }

    suspend fun orbit(ship: String) = shipAction(ship, "orbit")

    suspend fun dock(ship: String) = shipAction(ship, "dock")

    suspend fun navigate(
        ship: String,
        waypoint: String,
    ) = shipAction(ship, "navigate") { json(DestinationRequest(waypoint)) }

    suspend fun warp(
        ship: String,
        waypoint: String,
    ) = shipAction(ship, "warp") { json(DestinationRequest(waypoint)) }

    suspend fun jump(
        ship: String,
        waypoint: String,
    ) = shipAction(ship, "jump") { json(DestinationRequest(waypoint)) }

    suspend fun setFlightMode(
        ship: String,
        mode: String,
    ) = execute(HttpMethod.Patch, "fleet", ship, "flight-mode") { json(FlightModeRequest(mode)) }

    suspend fun refuel(ship: String): TradeResult = call(HttpMethod.Post, "fleet", ship, "refuel-ship") { json(JsonObject(emptyMap())) }

    suspend fun repairPrice(ship: String): Transaction = call(HttpMethod.Get, "fleet", ship, "repair")

    suspend fun repair(ship: String) = shipAction(ship, "repair")

    suspend fun scrapPrice(ship: String): Transaction = call(HttpMethod.Get, "fleet", ship, "scrap")

    suspend fun scrap(ship: String) = shipAction(ship, "scrap")

    suspend fun jettison(
        ship: String,
        cargo: CargoRequest,
    ) = shipAction(ship, "jettison-resources") { json(cargo) }

    suspend fun sell(
        ship: String,
        cargo: CargoRequest,
    ): TradeResult = call(HttpMethod.Post, "fleet", ship, "sell-cargo") { json(cargo) }

    suspend fun buy(
        ship: String,
        cargo: CargoRequest,
    ): TradeResult = call(HttpMethod.Post, "fleet", ship, "purchase-cargo") { json(cargo) }

    suspend fun survey(ship: String): SurveyResult = call(HttpMethod.Post, "fleet", ship, "create-survey")

    suspend fun extract(
        ship: String,
        survey: Survey? = null,
    ): ExtractResult =
        if (survey == null) {
            call(HttpMethod.Post, "fleet", ship, "extract-resource")
        } else {
            call(HttpMethod.Post, "fleet", ship, "extract-from-waypoint") { json(ExtractRequest(survey)) }
        }

    suspend fun siphon(ship: String): SiphonResult = call(HttpMethod.Post, "fleet", ship, "extract-gas")

    suspend fun refine(
        ship: String,
        product: String,
    ) = shipAction(ship, "refine-on-ship") { json(RefineRequest(product)) }

    suspend fun negotiateContract(ship: String) = shipAction(ship, "negotiate-contract")

    suspend fun install(
        ship: String,
        part: String,
    ) = execute(HttpMethod.Post, "fleet", ship, partKind(part)) { json(PartRequest(part)) }

    suspend fun remove(
        ship: String,
        part: String,
    ) = execute(HttpMethod.Delete, "fleet", ship, partKind(part)) { json(PartRequest(part)) }

    suspend fun systems(page: Int): Page<StarSystem> = call(HttpMethod.Get, "solar-system") { parameter("page", page) }

    suspend fun system(symbol: String): StarSystem = call(HttpMethod.Get, "solar-system", symbol)

    suspend fun waypoints(system: String): List<Waypoint> = allPages("solar-system", system, "waypoints")

    suspend fun waypoint(symbol: String): Waypoint = call(HttpMethod.Get, *waypointPath(symbol))

    suspend fun market(waypoint: String): Market = call(HttpMethod.Get, *waypointPath(waypoint), "market")

    suspend fun shipyard(waypoint: String): Shipyard = call(HttpMethod.Get, *waypointPath(waypoint), "shipyard")

    suspend fun jumpGate(waypoint: String): JumpGate = call(HttpMethod.Get, *waypointPath(waypoint), "jump-gate")

    suspend fun construction(waypoint: String): Construction = call(HttpMethod.Get, *waypointPath(waypoint), "construction")

    suspend fun supplyConstruction(
        waypoint: String,
        request: ShipCargoRequest,
    ) = execute(HttpMethod.Post, *waypointPath(waypoint), "construction") { json(request) }

    suspend fun supplyChain(): Map<String, List<String>> = call(HttpMethod.Get, "market", "supply-chain")

    suspend fun tradingPlaces(system: String): List<TradingPlace> = call(HttpMethod.Get, "market", "places", system)

    suspend fun bots(): List<Bot> = call(HttpMethod.Get, "automation", "bots")

    suspend fun startBot(
        ship: String,
        task: String,
    ) = execute(HttpMethod.Put, "automation", "bots", ship) { json(BotRequest(task)) }

    suspend fun stopBot(ship: String) = execute(HttpMethod.Delete, "automation", "bots", ship)

    suspend fun automaticRegistration(): RegistrationSettings = call(HttpMethod.Get, "automation", "registration")

    suspend fun setAutomaticRegistration(enabled: Boolean) =
        execute(if (enabled) HttpMethod.Put else HttpMethod.Delete, "automation", "registration")

    private fun partKind(symbol: String) = if (symbol.startsWith("MOUNT_")) "mount" else "module"

    private fun waypointPath(symbol: String) = arrayOf("solar-system", systemOf(symbol), "waypoints", symbol)

    private suspend fun shipAction(
        ship: String,
        action: String,
        configure: HttpRequestBuilder.() -> Unit = {},
    ) = execute(HttpMethod.Post, "fleet", ship, action, configure = configure)

    private suspend inline fun <reified T> allPages(vararg path: String): List<T> {
        val items = mutableListOf<T>()
        var page = 1
        do {
            val current =
                call<Page<T>>(HttpMethod.Get, *path) {
                    parameter("page", page++)
                }
            items += current.data
        } while (current.data.isNotEmpty() && items.size < current.meta.total)
        return items
    }

    private suspend fun execute(
        method: HttpMethod,
        vararg path: String,
        configure: HttpRequestBuilder.() -> Unit = {},
    ) {
        send(method, path.toList(), configure)
    }

    private inline fun <reified T> HttpRequestBuilder.json(body: T) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }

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
        ApiException(tr("The server sent an unexpected response"), response.status.value)

    private suspend fun send(
        method: HttpMethod,
        path: List<String>,
        configure: HttpRequestBuilder.() -> Unit,
    ): HttpResponse {
        val response =
            try {
                val token = session.accessToken()
                val first = request(method, path, token, configure)
                val renewed = token?.takeIf { first.status == HttpStatusCode.Unauthorized }?.let { session.renewedToken(it) }
                if (renewed == null) first else request(method, path, renewed, configure)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                throw ApiException(tr("No connection to the server"))
            }
        if (response.status.isSuccess()) {
            if (method != HttpMethod.Get) mutableChanges.update { it + 1 }
            return response
        }
        if (response.status == HttpStatusCode.Unauthorized) session.signOut()
        throw response.toException()
    }

    private suspend fun request(
        method: HttpMethod,
        path: List<String>,
        token: String?,
        configure: HttpRequestBuilder.() -> Unit,
    ) = http.request {
        this.method = method
        url {
            takeFrom(baseUrl)
            appendPathSegments(listOf("api") + path)
        }
        token?.let(::bearerAuth)
        configure()
    }

    private suspend fun HttpResponse.toException(): ApiException {
        val error =
            try {
                body<ApiError>()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ApiError(tr("The server answered with status {0}", status.value))
            }
        return ApiException((listOf(error.message) + error.details).joinToString(": ", transform = ::trGame), status.value)
    }
}
