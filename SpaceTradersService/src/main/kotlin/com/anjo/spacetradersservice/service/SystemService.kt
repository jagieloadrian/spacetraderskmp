package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.exception.NonValidActionException
import com.anjo.spacetradersservice.generated.apis.SystemsApi
import com.anjo.spacetradersservice.generated.models.Construction
import com.anjo.spacetradersservice.generated.models.ConstructionSupplyResponseData
import com.anjo.spacetradersservice.generated.models.JumpGate
import com.anjo.spacetradersservice.generated.models.Market
import com.anjo.spacetradersservice.generated.models.Shipyard
import com.anjo.spacetradersservice.generated.models.SupplyConstructionRequest
import com.anjo.spacetradersservice.generated.models.System
import com.anjo.spacetradersservice.generated.models.SystemResponse
import com.anjo.spacetradersservice.generated.models.SystemWaypointsResponse
import com.anjo.spacetradersservice.generated.models.Waypoint
import com.anjo.spacetradersservice.generated.models.WaypointTraitSymbol
import com.anjo.spacetradersservice.generated.models.WaypointType
import com.anjo.spacetradersservice.utils.Constants.MAX_PAGE_SIZE
import com.anjo.spacetradersservice.utils.prepareToken
import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.stereotype.Service

@Service
class SystemService(
    private val systemsApi: SystemsApi,
    private val marketPriceService: MarketPriceService,
) {
    suspend fun getAllSystems(page: Int): SystemResponse =
        systemsApi
            .getSystems(page, MAX_PAGE_SIZE)
            .awaitSingle()

    suspend fun getSystem(systemId: String): System =
        systemsApi
            .getSystem(systemId)
            .awaitSingle()
            .data

    suspend fun getSystemWaypoints(
        systemId: String,
        page: Int,
        type: WaypointType?,
        traits: List<WaypointTraitSymbol>,
    ): SystemWaypointsResponse =
        systemsApi
            .getSystemWaypoints(systemSymbol = systemId, page = page, limit = MAX_PAGE_SIZE, type = type, traits = traits.ifEmpty { null })
            .awaitSingle()

    suspend fun getWaypoint(
        systemId: String,
        waypointSymbol: String,
    ): Waypoint =
        systemsApi
            .getWaypoint(systemId, waypointSymbol)
            .awaitSingle()
            .data

    suspend fun getMarket(
        systemId: String,
        waypointSymbol: String,
        token: String?,
    ): Market =
        systemsApi
            .getMarket(systemId, waypointSymbol, token?.let(::prepareToken))
            .awaitSingle()
            .data
            .also { marketPriceService.record(it) }

    suspend fun getShipyard(
        systemId: String,
        waypointSymbol: String,
        token: String?,
    ): Shipyard =
        systemsApi
            .getShipyard(systemId, waypointSymbol, token?.let(::prepareToken))
            .awaitSingle()
            .data

    suspend fun getJumpGate(
        systemId: String,
        waypointSymbol: String,
    ): JumpGate =
        systemsApi
            .getJumpGate(systemId, waypointSymbol)
            .awaitSingle()
            .data

    suspend fun getConstruction(
        systemId: String,
        waypointSymbol: String,
    ): Construction =
        systemsApi
            .getConstruction(systemId, waypointSymbol)
            .awaitSingle()
            .data

    suspend fun supplyConstruction(
        systemId: String,
        waypointSymbol: String,
        token: String,
        request: SupplyConstructionRequest,
    ): ConstructionSupplyResponseData =
        when (isUnderConstruction(systemId, waypointSymbol)) {
            true -> {
                systemsApi
                    .supplyConstruction(systemId, waypointSymbol, prepareToken(token), request)
                    .awaitSingle()
                    .data
            }

            false -> {
                throw NonValidActionException("Waypoint is not under construction")
            }
        }

    suspend fun isUnderConstruction(
        systemId: String,
        waypointSymbol: String,
    ): Boolean =
        getWaypoint(systemId, waypointSymbol)
            .isUnderConstruction
}
