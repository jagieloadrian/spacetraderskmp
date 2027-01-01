package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Chart
import com.anjo.spacetradersserver.model.Construction
import com.anjo.spacetradersserver.model.ConstructionMaterial
import com.anjo.spacetradersserver.model.Faction
import com.anjo.spacetradersserver.model.JumpGate
import com.anjo.spacetradersserver.model.StarSystem
import com.anjo.spacetradersserver.model.Symbol
import com.anjo.spacetradersserver.model.SystemWaypoint
import com.anjo.spacetradersserver.model.TradeType
import com.anjo.spacetradersserver.model.Trait
import com.anjo.spacetradersserver.model.Waypoint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Instant

private const val SECTOR = "X1"
private const val BUILDER = "SERVER"
private const val GATE_LINKS = 3
private const val EXPORTS_PER_MARKET = 3
private val STAR_TYPES =
    listOf("NEUTRON_STAR", "RED_STAR", "ORANGE_STAR", "BLUE_STAR", "YOUNG_STAR", "WHITE_DWARF", "HYPERGIANT", "NEBULA", "UNSTABLE")
private val CLIMATES = listOf("ROCKY", "VOLCANIC", "FROZEN", "SWAMP", "BARREN", "TEMPERATE", "JUNGLE", "OCEAN", "DRY_SEABEDS")
private val SKIES = listOf("THIN_ATMOSPHERE", "BREATHABLE_ATMOSPHERE", "TOXIC_ATMOSPHERE", "CORROSIVE_ATMOSPHERE", "VIBRANT_AURORAS")
private val SETTLEMENTS = listOf("SCATTERED_SETTLEMENTS", "SPRAWLING_CITIES", "INDUSTRIAL", "HIGH_TECH", "RESEARCH_FACILITY", "TRADING_HUB")
private val CONSUMER_GOODS = listOf("FOOD", "CLOTHING", "MEDICINE", "JEWELRY", "FABRICS", "EQUIPMENT", "MACHINERY", "DRUGS")
private val INDUSTRY = Catalog.supplyChain.keys - "FUEL"
private val FACTIONS =
    listOf(
        Triple("COSMIC", "Cosmic Engineers", "Scientists and engineers who turn dead worlds into places to live."),
        Triple("VOID", "Voidfarers", "Nomads who live on ships and know every quiet route between the stars."),
        Triple("GALACTIC", "Galactic Alliance", "Many small nations that trade together and protect each other."),
        Triple("QUANTUM", "Quantum Federation", "Researchers who believe that every problem has a technical solution."),
        Triple("DOMINION", "Stellar Dominion", "A proud military empire that values order, discipline and strong fleets."),
    )
private val FACTION_TRAITS =
    listOf("INNOVATIVE", "BOLD", "CURIOUS", "COMMERCIAL", "FREE_MARKETS", "INDUSTRIOUS", "EXPLORATORY", "WELCOMING")
private val CONSTELLATIONS = listOf("Alpha", "Beta", "Gamma", "Delta", "Epsilon", "Zeta", "Eta", "Theta", "Iota", "Kappa")
private val STATION_SHIPS = listOf("SHIP_PROBE", "SHIP_LIGHT_SHUTTLE", "SHIP_LIGHT_HAULER")
private val MINING_SHIPS = listOf("SHIP_MINING_DRONE", "SHIP_SIPHON_DRONE", "SHIP_SURVEYOR", "SHIP_ORE_HOUND")
private val LARGE_SHIPS =
    listOf(
        "SHIP_COMMAND_FRIGATE",
        "SHIP_EXPLORER",
        "SHIP_INTERCEPTOR",
        "SHIP_REFINING_FREIGHTER",
        "SHIP_HEAVY_FREIGHTER",
        "SHIP_BULK_FREIGHTER",
    )

fun distance(
    x1: Int,
    y1: Int,
    x2: Int,
    y2: Int,
): Double = hypot((x1 - x2).toDouble(), (y1 - y2).toDouble())

class Universe(
    val factions: List<Faction>,
    val systems: List<StarSystem>,
    val waypoints: List<Waypoint>,
    val markets: Map<String, MarketRecord>,
    val shipyards: Map<String, ShipyardRecord>,
    val gates: List<JumpGate>,
    val constructions: List<Construction>,
)

fun withDescription(faction: Faction) =
    faction.copy(description = FACTIONS.firstOrNull { it.first == faction.symbol }?.third ?: faction.description)

fun generateUniverse(
    seed: Long,
    size: Int,
    now: Instant,
): Universe {
    require(size >= 2 * FACTIONS.size) { "The universe needs at least ${2 * FACTIONS.size} systems" }
    return UniverseGenerator(Random(seed), size, now).generate()
}

private class Body(
    val symbol: String,
    val type: String,
    val x: Int,
    val y: Int,
    val parent: Body?,
    val traits: MutableList<String>,
) {
    val orbitals = mutableListOf<Body>()
}

private class SystemPlan(
    val symbol: String,
    val x: Int,
    val y: Int,
    val faction: String?,
    val constellation: String,
    val name: String,
) {
    val bodies = mutableListOf<Body>()
    var groups = 0
    var number = 0
}

private class UniverseGenerator(
    private val random: Random,
    private val size: Int,
    private val now: Instant,
) {
    private val markets = linkedMapOf<String, MarketRecord>()
    private val shipyards = linkedMapOf<String, ShipyardRecord>()

    fun generate(): Universe {
        val plans = placeSystems()
        plans.forEach { if (it.faction == null) fillRemote(it) else fillHome(it) }
        val factions =
            FACTIONS.map { (symbol, name, description) ->
                val headquarters =
                    plans
                        .first { it.faction == symbol }
                        .bodies
                        .first()
                        .symbol
                val traits = FACTION_TRAITS.shuffled(random).take(3).map { described(it, "Faction trait") }
                Faction(symbol, name, description, headquarters, traits, isRecruiting = true)
            }
        val homeGates = plans.filter { it.faction != null }.map { gateOf(it) }
        val materials = listOf(ConstructionMaterial("FAB_MATS", 1600), ConstructionMaterial("ADVANCED_CIRCUITRY", 400))
        return Universe(
            factions,
            plans.map(::toSystem),
            plans.flatMap { plan -> plan.bodies.map { toWaypoint(plan, it) } },
            markets,
            shipyards,
            connectGates(plans),
            homeGates.map { Construction(it, materials, isComplete = false) },
        )
    }

    private fun placeSystems(): List<SystemPlan> {
        val symbols = linkedSetOf<String>()
        while (symbols.size < size) symbols += "$SECTOR-${letter()}${letter()}${random.nextInt(1, 100)}"
        val radius = 150 * kotlin.math.sqrt(size.toDouble())
        return symbols.mapIndexed { index, symbol ->
            val angle = random.nextDouble(2 * PI)
            val reach = radius * kotlin.math.sqrt(random.nextDouble())
            val constellation = CONSTELLATIONS[index % CONSTELLATIONS.size]
            SystemPlan(
                symbol,
                (reach * cos(angle)).roundToInt(),
                (reach * sin(angle)).roundToInt(),
                FACTIONS.getOrNull(index)?.first,
                constellation,
                "$constellation ${index / CONSTELLATIONS.size + 1}",
            )
        }
    }

    private fun letter() = 'A' + random.nextInt(26)

    private fun fillHome(plan: SystemPlan) {
        val capital = plan.add("PLANET", 15..30, planetTraits())
        val port = plan.addOrbital(capital, "ORBITAL_STATION")
        val capitalMoon = plan.addOrbital(capital, "MOON")
        plan.add("ENGINEERED_ASTEROID", 25..45, listOf("COMMON_METAL_DEPOSITS", "HOLLOWED_INTERIOR", "MARKETPLACE"))
        val giant = plan.add("GAS_GIANT", 40..65, listOf("JOVIAN", "STRONG_GRAVITY"))
        val yard = plan.addOrbital(giant, "ORBITAL_STATION")
        val planets = List(3) { plan.add("PLANET", 55..95, planetTraits()) }
        val moons = planets.map { plan.addOrbital(it, if (random.nextBoolean()) "MOON" else "ORBITAL_STATION") }
        val base = plan.add("ASTEROID_BASE", 90..130, listOf("OUTPOST"))
        val fuelStations = listOf(plan.add("FUEL_STATION", 100..130), plan.add("FUEL_STATION", 170..210))
        val gate = plan.add("JUMP_GATE", 230..300)
        repeat(12) { plan.add("ASTEROID", 80..320, asteroidTraits()) }

        val industrial = listOf(capital, port, capitalMoon, yard, base) + planets + moons
        val exports = INDUSTRY.shuffled(random)
        industrial.forEachIndexed { index, body ->
            addMarket(body, exports.filterIndexed { position, _ -> position % industrial.size == index })
        }
        addFuelMarket(plan.bodies.first { it.type == "ENGINEERED_ASTEROID" })
        fuelStations.forEach { addFuelMarket(it) }
        addFuelMarket(gate, "ANTIMATTER")
        gate.traits += "UNDER_CONSTRUCTION"
        addShipyard(port, STATION_SHIPS)
        addShipyard(yard, MINING_SHIPS)
        addShipyard(planets.first(), LARGE_SHIPS)
    }

    private fun fillRemote(plan: SystemPlan) {
        repeat(random.nextInt(1, 5)) {
            val body = plan.add("PLANET", 15..120, planetTraits())
            if (random.nextInt(3) == 0) addMarket(body, INDUSTRY.shuffled(random).take(EXPORTS_PER_MARKET))
            if (random.nextInt(6) == 0) addShipyard(body, (STATION_SHIPS + MINING_SHIPS + LARGE_SHIPS).shuffled(random).take(4))
            if (random.nextInt(3) == 0) plan.addOrbital(body, "MOON")
        }
        if (random.nextBoolean()) plan.add("GAS_GIANT", 40..150, listOf("JOVIAN"))
        repeat(random.nextInt(0, 8)) { plan.add("ASTEROID", 60..250, asteroidTraits()) }
        addFuelMarket(plan.add("FUEL_STATION", 60..150))
        addFuelMarket(plan.add("JUMP_GATE", 80..200), "ANTIMATTER")
        plan.bodies.filter { it.type != "JUMP_GATE" && it.type != "FUEL_STATION" }.forEach { it.traits += "UNCHARTED" }
    }

    private fun planetTraits() = listOf(CLIMATES.random(random), SKIES.random(random), SETTLEMENTS.random(random))

    private fun asteroidTraits(): List<String> {
        val deposit =
            when (random.nextInt(10)) {
                in 0..3 -> "COMMON_METAL_DEPOSITS"
                in 4..6 -> "MINERAL_DEPOSITS"
                in 7..8 -> "PRECIOUS_METAL_DEPOSITS"
                else -> "RARE_METAL_DEPOSITS"
            }
        return listOf(deposit, listOf("DEEP_CRATERS", "SHALLOW_CRATERS", "DEBRIS_CLUSTER").random(random))
    }

    private fun SystemPlan.add(
        type: String,
        orbit: IntRange,
        traits: List<String> = emptyList(),
    ): Body {
        val angle = random.nextDouble(2 * PI)
        val radius = orbit.random(random)
        val name = "$symbol-${groupName(groups++)}${++number}"
        return Body(name, type, (radius * cos(angle)).roundToInt(), (radius * sin(angle)).roundToInt(), null, traits.toMutableList())
            .also { bodies += it }
    }

    private fun SystemPlan.addOrbital(
        parent: Body,
        type: String,
    ): Body {
        val group = parent.symbol.substringAfterLast('-').takeWhile { it.isLetter() }
        val traits = mutableListOf(if (type == "MOON") "BARREN" else "OUTPOST")
        return Body("$symbol-$group${++number}", type, parent.x, parent.y, parent, traits).also {
            parent.orbitals += it
            bodies += it
        }
    }

    private fun groupName(index: Int): String = if (index < 26) "${'A' + index}" else "${'A' + index / 26 - 1}${'A' + index % 26}"

    private fun addMarket(
        body: Body,
        exports: List<String>,
    ) {
        val inputs = exports.flatMap { Catalog.supplyChain.getValue(it) }
        val imports = (inputs + CONSUMER_GOODS.shuffled(random).take(3)).distinct() - exports.toSet()
        body.traits += "MARKETPLACE"
        markets[body.symbol] =
            MarketRecord(
                exports.map { good(it, TradeType.EXPORT) } + imports.map { good(it, TradeType.IMPORT) } + good("FUEL", TradeType.EXCHANGE),
            )
    }

    private fun addFuelMarket(
        body: Body,
        vararg others: String,
    ) {
        if ("MARKETPLACE" !in body.traits) body.traits += "MARKETPLACE"
        markets[body.symbol] = MarketRecord((listOf("FUEL") + others).map { good(it, TradeType.EXCHANGE) })
    }

    private fun addShipyard(
        body: Body,
        types: List<String>,
    ) {
        body.traits += "SHIPYARD"
        shipyards[body.symbol] = ShipyardRecord(types)
        val equipment =
            types.flatMap { type ->
                Catalog.ships.getValue(type).let { ship ->
                    ship.mounts.map { it.symbol } +
                        ship.modules.map { it.symbol }
                }
            }
        val market = markets[body.symbol] ?: MarketRecord(listOf(good("FUEL", TradeType.EXCHANGE))).also { body.traits += "MARKETPLACE" }
        markets[body.symbol] = market.copy(goods = market.goods + equipment.distinct().map { good(it, TradeType.EXCHANGE) })
    }

    private fun good(
        symbol: String,
        type: TradeType,
    ) = GoodState(symbol, type, random.nextDouble(0.95, 1.05), equilibrium(type) + random.nextDouble(-10.0, 10.0), now)

    private fun gateOf(plan: SystemPlan) = plan.bodies.first { it.type == "JUMP_GATE" }.symbol

    private fun connectGates(plans: List<SystemPlan>): List<JumpGate> {
        val links = plans.associateWith { linkedSetOf<SystemPlan>() }
        val joined = mutableListOf(plans.first())
        plans.drop(1).forEach { plan ->
            val nearest = joined.minBy { distance(plan.x, plan.y, it.x, it.y) }
            val neighbours = plans.filter { it != plan }.sortedBy { distance(plan.x, plan.y, it.x, it.y) }.take(GATE_LINKS)
            (neighbours + nearest).forEach { other ->
                links.getValue(plan) += other
                links.getValue(other) += plan
            }
            joined += plan
        }
        return plans.map { plan -> JumpGate(gateOf(plan), links.getValue(plan).map(::gateOf)) }
    }

    private fun toSystem(plan: SystemPlan) =
        StarSystem(
            plan.symbol,
            SECTOR,
            STAR_TYPES.random(random),
            plan.x,
            plan.y,
            plan.bodies.map { body ->
                SystemWaypoint(body.symbol, body.type, body.x, body.y, body.orbitals.map { Symbol(it.symbol) }, body.parent?.symbol)
            },
            listOfNotNull(plan.faction?.let(::Symbol)),
            plan.constellation,
            plan.name,
        )

    private fun toWaypoint(
        plan: SystemPlan,
        body: Body,
    ): Waypoint {
        val charted = "UNCHARTED" !in body.traits
        return Waypoint(
            body.symbol,
            body.type,
            plan.symbol,
            body.x,
            body.y,
            body.orbitals.map { Symbol(it.symbol) },
            body.parent?.symbol,
            plan.faction?.let(::Symbol),
            body.traits.map { described(it, "Trait") },
            chart = if (charted) Chart(body.symbol, BUILDER, now) else null,
            isUnderConstruction = "UNDER_CONSTRUCTION" in body.traits,
        )
    }
}

fun equilibrium(type: TradeType): Double =
    when (type) {
        TradeType.EXPORT -> 68.0
        TradeType.IMPORT -> 40.0
        TradeType.EXCHANGE -> 50.0
    }
