package com.anjo.spacetraders

import com.anjo.spacetraders.api.Agent
import com.anjo.spacetraders.api.Bot
import com.anjo.spacetraders.api.CargoItem
import com.anjo.spacetraders.api.Contract
import com.anjo.spacetraders.api.ContractPayment
import com.anjo.spacetraders.api.ContractTerms
import com.anjo.spacetraders.api.Cooldown
import com.anjo.spacetraders.api.Delivery
import com.anjo.spacetraders.api.Deposit
import com.anjo.spacetraders.api.Faction
import com.anjo.spacetraders.api.Market
import com.anjo.spacetraders.api.Meta
import com.anjo.spacetraders.api.Page
import com.anjo.spacetraders.api.PricedGood
import com.anjo.spacetraders.api.RouteWaypoint
import com.anjo.spacetraders.api.ServerResets
import com.anjo.spacetraders.api.ServerStatus
import com.anjo.spacetraders.api.Ship
import com.anjo.spacetraders.api.ShipCargo
import com.anjo.spacetraders.api.ShipComponent
import com.anjo.spacetraders.api.ShipFuel
import com.anjo.spacetraders.api.ShipNav
import com.anjo.spacetraders.api.ShipOffer
import com.anjo.spacetraders.api.ShipPart
import com.anjo.spacetraders.api.ShipRegistration
import com.anjo.spacetraders.api.ShipRoute
import com.anjo.spacetraders.api.ShipTypeEntry
import com.anjo.spacetraders.api.Shipyard
import com.anjo.spacetraders.api.StarSystem
import com.anjo.spacetraders.api.Survey
import com.anjo.spacetraders.api.SystemWaypoint
import com.anjo.spacetraders.api.TradeGood
import com.anjo.spacetraders.api.TradingPlace
import com.anjo.spacetraders.api.Trait
import com.anjo.spacetraders.api.Waypoint
import kotlinx.serialization.json.Json
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

object Samples {
    val now = Instant.parse("2026-12-29T12:00:00Z")
    val clock =
        object : Clock {
            override fun now() = now
        }
    val status = ServerStatus("Online", "v2.3.0", "2026-12-27", ServerResets(now + 97.hours, "weekly"))
    val agent = Agent("ORION", "X1-UA6-A1", 175_000, "COSMIC", 2)
    val factions =
        listOf(
            Faction("COSMIC", "Cosmic Engineers", "Scientists and engineers who terraform new worlds.", isRecruiting = true),
            Faction("VOID", "Voidfarers", "Nomads of deep space.", isRecruiting = true),
            Faction("ANCIENTS", "The Ancients", "Closed to newcomers.", isRecruiting = false),
        )
    val delivery = Delivery("IRON_ORE", "X1-UA6-H50", unitsRequired = 60, unitsFulfilled = 12)
    val contract =
        Contract(
            "contract-1",
            "COSMIC",
            "PROCUREMENT",
            ContractTerms(now + 150.hours, ContractPayment(12_000, 48_500), listOf(delivery)),
            accepted = true,
            fulfilled = false,
        )
    val offeredContract = contract.copy(id = "contract-2", accepted = false)
    val ship =
        Ship(
            "ORION-1",
            ShipRegistration("COMMAND"),
            nav(ShipNav.IN_ORBIT),
            Cooldown(),
            listOf(ShipPart("MODULE_CARGO_HOLD_I", "Cargo Hold"), ShipPart("MODULE_ORE_REFINERY_I", "Ore Refinery")),
            listOf(ShipPart("MOUNT_MINING_LASER_I", "Mining Laser I"), ShipPart("MOUNT_SURVEYOR_I", "Surveyor I")),
            ShipCargo(80, 65, listOf(CargoItem("IRON_ORE", "Iron Ore", 60), CargoItem("MOUNT_GAS_SIPHON_I", "Gas Siphon I", 5))),
            ShipFuel(320, 400),
            frame = ShipComponent("FRAME_FRIGATE", "Frigate"),
        )
    private val gasGiant = RouteWaypoint("X1-UA6-C5", "GAS_GIANT", 10, -58)
    val dockedShip = ship.copy(nav = nav(ShipNav.DOCKED))
    val flyingShip = ship.copy(symbol = "ORION-2", nav = nav(ShipNav.IN_TRANSIT))
    val distantShip =
        ship.copy(
            symbol = "ORION-3",
            nav =
                nav(
                    ShipNav.IN_ORBIT,
                ).copy(waypointSymbol = "X1-UA6-C5", route = nav(ShipNav.IN_ORBIT).route.copy(destination = gasGiant)),
        )
    val survey = Survey("signature-1", "X1-UA6-H50", listOf(Deposit("IRON_ORE"), Deposit("COPPER_ORE")), now + 20.minutes, "LARGE")
    val system =
        StarSystem(
            "X1-UA6",
            "ORANGE_STAR",
            10,
            -20,
            listOf(
                SystemWaypoint("X1-UA6-A1", "PLANET", -20, 14),
                SystemWaypoint("X1-UA6-A2", "ORBITAL_STATION", -20, 14, orbits = "X1-UA6-A1"),
                SystemWaypoint("X1-UA6-A3", "MOON", -20, 14, orbits = "X1-UA6-A1"),
                SystemWaypoint("X1-UA6-H50", "PLANET", 40, 0),
                SystemWaypoint("X1-UA6-C5", "GAS_GIANT", 10, -58),
                SystemWaypoint("X1-UA6-D8", "ASTEROID_BASE", -90, -70),
                SystemWaypoint("X1-UA6-F9", "FUEL_STATION", 60, 120),
                SystemWaypoint("X1-UA6-I10", "JUMP_GATE", -210, 150),
            ) +
                (1..16).map {
                    val distance = 80 + it * 15
                    SystemWaypoint("X1-UA6-B$it", "ASTEROID", (distance * cos(it * 1.7)).toInt(), (distance * sin(it * 1.7)).toInt())
                },
        )
    val galaxy =
        listOf(system) +
            (1..60).map {
                val types = listOf("RED_STAR", "BLUE_STAR", "YOUNG_STAR", "WHITE_DWARF", "BLACK_HOLE")
                val x = (it * 9 * cos(it * 0.7)).toInt()
                val y = (it * 9 * sin(it * 0.7)).toInt()
                StarSystem("X1-S$it", types[it % types.size], x, y, emptyList())
            }
    val systems = Page(listOf(system, system.copy(symbol = "X1-ZZ9", x = 300)), Meta(total = 8_498, page = 1, limit = 20))
    val waypoint =
        Waypoint(
            "X1-UA6-H50",
            "PLANET",
            "X1-UA6",
            12,
            -40,
            listOf(Trait(Trait.MARKETPLACE, "Marketplace"), Trait(Trait.SHIPYARD, "Shipyard")),
            isUnderConstruction = false,
        )
    val market =
        Market(
            waypoint.symbol,
            exports = listOf(TradeGood("IRON", "Iron")),
            imports = listOf(TradeGood("IRON_ORE", "Iron Ore")),
            exchange = emptyList(),
            tradeGoods =
                listOf(
                    PricedGood("IRON", "EXPORT", 20, "MODERATE", purchasePrice = 210, sellPrice = 190),
                    PricedGood("IRON_ORE", "IMPORT", 40, "SCARCE", purchasePrice = 62, sellPrice = 58),
                ),
        )
    val shipyard =
        Shipyard(
            waypoint.symbol,
            listOf(ShipTypeEntry("SHIP_MINING_DRONE")),
            listOf(ShipOffer("SHIP_MINING_DRONE", "Mining Drone", "A small unmanned vessel for mining.", 41_200)),
        )

    val places =
        listOf(
            TradingPlace("X1-UA6-H50", 40, 0, sells = setOf("IRON"), buys = setOf("IRON_ORE")),
            TradingPlace("X1-UA6-D8", -90, -70, sells = setOf("IRON_ORE"), buys = emptySet()),
            TradingPlace("X1-UA6-A2", -20, 14, sells = setOf("IRON_ORE"), buys = setOf("MOUNT_GAS_SIPHON_I")),
        )
    val emptyShip = dockedShip.copy(cargo = ShipCargo(80, 0, emptyList()))
    val miningShip =
        emptyShip.copy(
            nav = emptyShip.nav.copy(route = emptyShip.nav.route.copy(destination = RouteWaypoint("X1-UA6-H50", "ASTEROID", 40, 0))),
        )

    val wornShip = miningShip.copy(frame = ship.frame.copy(condition = 0.86), engine = ShipComponent(condition = 0.42))

    val bots =
        listOf(
            Bot("ORION-1", "MINING", active = true, "Extracted 5 IRON_ORE, cargo 25 of 80", now),
            Bot("ORION-9", "TRADING", active = false, "The ship does not exist", now),
        )

    private fun nav(status: String) =
        ShipNav(
            "X1-UA6",
            "X1-UA6-H50",
            ShipRoute(
                RouteWaypoint("X1-UA6-H50", "PLANET", 40, 0),
                if (status == ShipNav.IN_TRANSIT) now + 7.minutes else now,
                now - 21.minutes,
                RouteWaypoint("X1-UA6-I10", "JUMP_GATE", -210, 150),
            ),
            status,
            "CRUISE",
        )
}

inline fun <reified T> FakeBackend.on(
    route: String,
    body: T,
) = on(route, Json.encodeToString(body))

fun <T> pageOf(vararg items: T) = Page(items.toList(), Meta(items.size, 1, 20))
