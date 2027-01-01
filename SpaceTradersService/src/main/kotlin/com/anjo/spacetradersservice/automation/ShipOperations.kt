package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.apis.AgentsApi
import com.anjo.spacetradersservice.generated.apis.ContractsApi
import com.anjo.spacetradersservice.generated.apis.FleetApi
import com.anjo.spacetradersservice.generated.models.Agent
import com.anjo.spacetradersservice.generated.models.Contract
import com.anjo.spacetradersservice.generated.models.DeliverContractRequest
import com.anjo.spacetradersservice.generated.models.ExtractShipResponseData
import com.anjo.spacetradersservice.generated.models.JettisonRequest
import com.anjo.spacetradersservice.generated.models.JumpShipRequest
import com.anjo.spacetradersservice.generated.models.Market
import com.anjo.spacetradersservice.generated.models.NavigateShipRequest
import com.anjo.spacetradersservice.generated.models.PatchShipNavRequest
import com.anjo.spacetradersservice.generated.models.PurchaseCargoRequest
import com.anjo.spacetradersservice.generated.models.RefuelShipRequest
import com.anjo.spacetradersservice.generated.models.SellCargoRequest
import com.anjo.spacetradersservice.generated.models.Ship
import com.anjo.spacetradersservice.generated.models.ShipNavFlightMode
import com.anjo.spacetradersservice.generated.models.ShipNavStatus
import com.anjo.spacetradersservice.generated.models.ShipRefineRequest
import com.anjo.spacetradersservice.generated.models.ShipRefineResponseData
import com.anjo.spacetradersservice.generated.models.SiphonShipResponseData
import com.anjo.spacetradersservice.generated.models.Survey
import com.anjo.spacetradersservice.generated.models.SurveyShipResponseData
import com.anjo.spacetradersservice.generated.models.TradeSymbol
import com.anjo.spacetradersservice.generated.models.TransferCargoRequest
import com.anjo.spacetradersservice.service.SystemService
import com.anjo.spacetradersservice.utils.Constants.MAX_PAGE_SIZE
import com.anjo.spacetradersservice.utils.prepareToken
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.client.WebClientResponseException
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toKotlinDuration

private val logger = KotlinLogging.logger {}

private const val FUEL = "FUEL"
private const val FUEL_UNIT = 100
private val CONTRACTS_LIFETIME = 1.minutes
private val ARRIVAL_MARGIN = 1.seconds

fun timeUntil(moment: Instant): Duration =
    java.time.Duration
        .between(Instant.now(), moment)
        .toKotlinDuration()
        .coerceAtLeast(Duration.ZERO) + ARRIVAL_MARGIN

fun Ship.unitsOf(good: String): Int = cargo.inventory.firstOrNull { it.symbol.value == good }?.units ?: 0

val Ship.freeSpace: Int get() = cargo.capacity - cargo.units

val Ship.isDocked: Boolean get() = nav.status == ShipNavStatus.DOCKED

@Component
class ShipOperations(
    private val fleetApi: FleetApi,
    private val contractsApi: ContractsApi,
    private val agentsApi: AgentsApi,
    private val systemService: SystemService,
    private val atlas: SystemAtlas,
) {
    private val contracts = ConcurrentHashMap<String, Cached<List<Contract>>>()

    suspend fun ship(
        symbol: String,
        token: String,
    ): Ship = fleetApi.getMyShip(symbol, prepareToken(token)).awaitSingle().data

    suspend fun agent(token: String): Agent = agentsApi.getMyAgent(prepareToken(token)).awaitSingle().data

    suspend fun travel(
        ship: Ship,
        target: String,
        token: String,
    ): BotStep {
        val map = atlas.map(ship.nav.systemSymbol)
        val distance = ceil(map.distance(ship.nav.waypointSymbol, target)).toInt()
        val fuel = refuel(ship, map, distance, token)
        val mode =
            if (ship.fuel.capacity == 0 || fuel > distance) ShipNavFlightMode.CRUISE else ShipNavFlightMode.DRIFT
        fleetApi.orbitShip(ship.symbol, prepareToken(token)).awaitSingle()
        if (ship.nav.flightMode != mode) {
            fleetApi.patchShipNav(ship.symbol, prepareToken(token), PatchShipNavRequest(mode)).awaitSingle()
        }
        val route =
            fleetApi
                .navigateShip(ship.symbol, prepareToken(token), NavigateShipRequest(target))
                .awaitSingle()
                .data
                .nav
                .route
        return BotStep("Flying to $target", timeUntil(route.arrival.toInstant()))
    }

    suspend fun dock(
        ship: Ship,
        token: String,
    ) {
        if (!ship.isDocked) fleetApi.dockShip(ship.symbol, prepareToken(token)).awaitSingle()
    }

    suspend fun orbit(
        ship: Ship,
        token: String,
    ) {
        if (ship.isDocked) fleetApi.orbitShip(ship.symbol, prepareToken(token)).awaitSingle()
    }

    suspend fun market(
        waypoint: String,
        token: String,
    ): Market = systemService.getMarket(waypoint.substringBeforeLast('-'), waypoint, token)

    suspend fun sell(
        ship: Ship,
        good: String,
        units: Int,
        token: String,
    ): Int =
        fleetApi
            .sellCargo(ship.symbol, prepareToken(token), SellCargoRequest(TradeSymbol.decode(good), units))
            .awaitSingle()
            .data
            .transaction
            .totalPrice

    suspend fun buy(
        ship: Ship,
        good: String,
        units: Int,
        token: String,
    ): Int =
        fleetApi
            .purchaseCargo(ship.symbol, prepareToken(token), PurchaseCargoRequest(TradeSymbol.decode(good), units))
            .awaitSingle()
            .data
            .transaction
            .totalPrice

    suspend fun jettison(
        ship: Ship,
        good: String,
        units: Int,
        token: String,
    ) {
        fleetApi
            .jettison(ship.symbol, prepareToken(token), JettisonRequest(TradeSymbol.decode(good), units))
            .awaitSingle()
    }

    suspend fun survey(
        ship: Ship,
        token: String,
    ): SurveyShipResponseData = fleetApi.createSurvey(ship.symbol, prepareToken(token)).awaitSingle().data

    suspend fun extract(
        ship: Ship,
        token: String,
    ): ExtractShipResponseData = fleetApi.extractResources(ship.symbol, prepareToken(token)).awaitSingle().data

    suspend fun extract(
        ship: Ship,
        survey: Survey,
        token: String,
    ): ExtractShipResponseData {
        val data = fleetApi.extractResourcesWithSurvey(ship.symbol, prepareToken(token), survey).awaitSingle().data
        return ExtractShipResponseData(data.cooldown, data.extraction, data.cargo, data.events)
    }

    suspend fun ships(token: String): List<Ship> {
        val ships = mutableListOf<Ship>()
        var page = 1
        do {
            val response = fleetApi.getMyShips(prepareToken(token), page++, MAX_PAGE_SIZE).awaitSingle()
            ships += response.data
        } while (response.data.isNotEmpty() && ships.size < response.meta.total)
        return ships
    }

    suspend fun siphon(
        ship: Ship,
        token: String,
    ): SiphonShipResponseData = fleetApi.siphonResources(ship.symbol, prepareToken(token)).awaitSingle().data

    suspend fun refine(
        ship: Ship,
        product: ShipRefineRequest.Produce,
        token: String,
    ): ShipRefineResponseData = fleetApi.shipRefine(ship.symbol, prepareToken(token), ShipRefineRequest(product)).awaitSingle().data

    suspend fun transfer(
        from: Ship,
        to: Ship,
        good: String,
        units: Int,
        token: String,
    ) {
        val request = TransferCargoRequest(TradeSymbol.decode(good), units, to.symbol)
        fleetApi.transferCargo(from.symbol, prepareToken(token), request).awaitSingle()
    }

    suspend fun jump(
        ship: Ship,
        gate: String,
        token: String,
    ) {
        fleetApi.jumpShip(ship.symbol, prepareToken(token), JumpShipRequest(gate)).awaitSingle()
    }

    suspend fun chart(
        ship: Ship,
        token: String,
    ) {
        fleetApi.createChart(ship.symbol, prepareToken(token)).awaitSingle()
    }

    suspend fun contracts(token: String): List<Contract> =
        contracts.computeIfAbsent(token) { Cached(CONTRACTS_LIFETIME) }.get { fetchContracts(token) }

    suspend fun accept(
        contract: Contract,
        token: String,
    ) {
        changingContracts(token) { contractsApi.acceptContract(contract.id, prepareToken(token)).awaitSingle() }
    }

    suspend fun deliver(
        contract: Contract,
        ship: Ship,
        good: String,
        units: Int,
        token: String,
    ): Contract =
        changingContracts(token) {
            contractsApi
                .deliverContract(contract.id, prepareToken(token), DeliverContractRequest(ship.symbol, good, units))
                .awaitSingle()
                .data
                .contract
        }

    suspend fun fulfill(
        contract: Contract,
        token: String,
    ) {
        changingContracts(token) { contractsApi.fulfillContract(contract.id, prepareToken(token)).awaitSingle() }
    }

    suspend fun negotiate(
        ship: Ship,
        token: String,
    ): Contract =
        changingContracts(token) {
            fleetApi
                .negotiateContract(ship.symbol, prepareToken(token))
                .awaitSingle()
                .data.contract
        }

    private suspend fun <T> changingContracts(
        token: String,
        change: suspend () -> T,
    ): T =
        try {
            change()
        } finally {
            contracts.remove(token)
        }

    private suspend fun fetchContracts(token: String): List<Contract> {
        val contracts = mutableListOf<Contract>()
        var page = 1
        do {
            val response = contractsApi.getContracts(prepareToken(token), page++, MAX_PAGE_SIZE).awaitSingle()
            contracts += response.data
        } while (response.data.isNotEmpty() && contracts.size < response.meta.total)
        return contracts
    }

    private suspend fun refuel(
        ship: Ship,
        map: SystemMap,
        distance: Int,
        token: String,
    ): Int {
        val here = map.post(ship.nav.waypointSymbol)
        val missing = ship.fuel.capacity - ship.fuel.current
        val enough = missing < minOf(FUEL_UNIT, ship.fuel.capacity / 2) && ship.fuel.current > distance
        if (here?.trades(FUEL) != true || missing == 0 || enough) return ship.fuel.current
        return try {
            dock(ship, token)
            fleetApi
                .refuelShip(ship.symbol, prepareToken(token), RefuelShipRequest())
                .awaitSingle()
                .data.fuel.current
        } catch (e: WebClientResponseException) {
            logger.warn { "Ship ${ship.symbol} flies without refuelling, the game answered ${e.statusCode}" }
            ship.fuel.current
        }
    }
}
