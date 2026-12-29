package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.models.Contract
import com.anjo.spacetradersservice.generated.models.ContractDeliverGood
import com.anjo.spacetradersservice.generated.models.ContractPayment
import com.anjo.spacetradersservice.generated.models.ContractTerms
import com.anjo.spacetradersservice.generated.models.Cooldown
import com.anjo.spacetradersservice.generated.models.Market
import com.anjo.spacetradersservice.generated.models.MarketTradeGood
import com.anjo.spacetradersservice.generated.models.Ship
import com.anjo.spacetradersservice.generated.models.ShipCargo
import com.anjo.spacetradersservice.generated.models.ShipCargoItem
import com.anjo.spacetradersservice.generated.models.ShipFuel
import com.anjo.spacetradersservice.generated.models.ShipMount
import com.anjo.spacetradersservice.generated.models.ShipNavStatus
import com.anjo.spacetradersservice.generated.models.ShipsSymbolResponse
import com.anjo.spacetradersservice.generated.models.SupplyLevel
import com.anjo.spacetradersservice.generated.models.TradeGood
import com.anjo.spacetradersservice.generated.models.TradeSymbol
import com.anjo.spacetradersservice.generated.models.Waypoint
import com.anjo.spacetradersservice.generated.models.WaypointType
import com.anjo.spacetradersservice.model.MarketPrice
import com.anjo.spacetradersservice.testutils.readJson
import tools.jackson.module.kotlin.jacksonObjectMapper
import tools.jackson.module.kotlin.readValue
import java.time.Instant
import java.time.OffsetDateTime

const val TOKEN = "token"
const val ASTEROID = "X1-T-B5"
const val ORE_MARKET = "X1-T-H50"
const val FAR_MARKET = "X1-T-K9"
const val IRON_MARKET = "X1-T-A1"

object GameSamples {
    private val baseShip =
        jacksonObjectMapper().readValue<ShipsSymbolResponse>(readJson("/jsonresponses/fleet/shipResponse.json")).data

    private val asteroids =
        listOf(waypoint(ASTEROID, WaypointType.ENGINEERED_ASTEROID, 0), waypoint("X1-T-Z1", WaypointType.ASTEROID, 1))
    private val posts =
        listOf(
            TradingPost(waypoint(FAR_MARKET, WaypointType.PLANET, 90), market(FAR_MARKET, imports = listOf("IRON_ORE"))),
            TradingPost(waypoint(ORE_MARKET, WaypointType.PLANET, 10), market(ORE_MARKET, imports = listOf("IRON_ORE"))),
            TradingPost(waypoint(IRON_MARKET, WaypointType.PLANET, 100), market(IRON_MARKET, exports = listOf("IRON"))),
        )

    val map: SystemMap = SystemMap(asteroids + posts.map { it.waypoint }, posts)

    fun ship(
        at: String = ASTEROID,
        cargo: Map<String, Int> = emptyMap(),
        capacity: Int = 40,
        status: ShipNavStatus = ShipNavStatus.IN_ORBIT,
        cooldown: Int = 0,
        mounts: List<ShipMount.Symbol> = listOf(ShipMount.Symbol.MOUNT_MINING_LASER_I),
        fuel: Int = 400,
        fuelCapacity: Int = 400,
    ): Ship {
        val type = map.waypoints.first { it.symbol == at }.type
        val destination =
            baseShip.nav.route.destination
                .copy(symbol = at, type = type, systemSymbol = "X1-T")
        return baseShip.copy(
            symbol = "SHIP-1",
            nav =
                baseShip.nav.copy(
                    systemSymbol = "X1-T",
                    waypointSymbol = at,
                    status = status,
                    route = baseShip.nav.route.copy(destination = destination),
                ),
            cooldown = Cooldown("SHIP-1", cooldown, cooldown),
            mounts = mounts.map { baseShip.mounts.first().copy(symbol = it) },
            cargo =
                ShipCargo(
                    capacity,
                    cargo.values.sum(),
                    cargo.map { (good, units) -> ShipCargoItem(TradeSymbol.valueOf(good), good, good, units) },
                ),
            fuel = ShipFuel(fuel, fuelCapacity),
        )
    }

    fun contract(
        good: String = "IRON_ORE",
        required: Int = 30,
        fulfilledUnits: Int = 0,
        accepted: Boolean = true,
        payment: Int = 10_000,
    ) = Contract(
        id = "contract",
        factionSymbol = "COSMIC",
        type = Contract.Type.PROCUREMENT,
        terms =
            ContractTerms(
                OffsetDateTime.now().plusDays(2),
                ContractPayment(1_000, payment),
                listOf(ContractDeliverGood(good, ORE_MARKET, required, fulfilledUnits)),
            ),
        accepted = accepted,
        fulfilled = false,
        expiration = OffsetDateTime.now().plusDays(1),
        deadlineToAccept = OffsetDateTime.now().plusDays(1),
    )

    fun market(
        symbol: String,
        exports: List<String> = emptyList(),
        imports: List<String> = emptyList(),
        offers: List<MarketTradeGood>? = null,
    ) = Market(symbol, exports.map(::good), imports.map(::good), emptyList(), tradeGoods = offers)

    fun offer(
        good: String,
        buy: Int,
        sell: Int,
        volume: Int = 20,
    ) = MarketTradeGood(TradeSymbol.valueOf(good), MarketTradeGood.Type.EXCHANGE, volume, SupplyLevel.MODERATE, buy, sell)

    fun price(
        waypoint: String,
        good: String,
        buy: Int,
        sell: Int,
        volume: Int = 20,
        observedAt: Instant = Instant.now(),
    ) = MarketPrice("X1-T", waypoint, good, offer(good, buy, sell, volume), observedAt)

    private fun good(symbol: String) = TradeGood(TradeSymbol.valueOf(symbol), symbol, symbol)

    private fun waypoint(
        symbol: String,
        type: WaypointType,
        x: Int,
    ) = Waypoint(symbol, type, "X1-T", x, 0, emptyList(), emptyList(), isUnderConstruction = false)
}
