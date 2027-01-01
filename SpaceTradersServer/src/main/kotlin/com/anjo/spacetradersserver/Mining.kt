package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.ConditionEvent
import com.anjo.spacetradersserver.model.Extraction
import com.anjo.spacetradersserver.model.Mount
import com.anjo.spacetradersserver.model.NavStatus
import com.anjo.spacetradersserver.model.Ship
import com.anjo.spacetradersserver.model.Survey
import com.anjo.spacetradersserver.model.Symbol
import com.anjo.spacetradersserver.model.TradeUnits
import com.anjo.spacetradersserver.model.Trait
import com.anjo.spacetradersserver.model.Waypoint
import com.anjo.spacetradersserver.model.Yield
import io.ktor.http.HttpStatusCode
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.minutes
import kotlin.time.DurationUnit

private const val COOLDOWN_BASE = 60
private const val COOLDOWN_PER_POWER = 10
private const val REFINE_INPUT = 100
private const val REFINE_OUTPUT = 10
private const val ASTEROID_LIMIT = 10.0
private const val ENGINEERED_LIMIT = 20.0
private const val WARNING_SHARE = 0.7
private const val REFINE_COOLDOWN = 60
private val LASER_YIELD = 0.4..1.0
private val SIPHON_YIELD = 0.7..1.4
private val SURVEY_LIFETIME = 20..60
private val SURVEY_USES = mapOf("SMALL" to 8, "MODERATE" to 20, "LARGE" to 45)

data class Extracted(
    val ship: Ship,
    val extraction: Extraction,
    val modifiers: List<Trait>,
    val events: List<ConditionEvent>,
)

private fun Ship.mounted(kind: String): List<Mount> = mounts.filter { it.symbol.startsWith("MOUNT_$kind") }

private fun Ship.requireMount(
    kind: String,
    code: Int,
): List<Mount> = mounted(kind).ifEmpty { gameError(code, "Ship $symbol has no ${readable(kind).lowercase()}") }

private fun Ship.requireModule(
    symbol: String,
    code: Int,
) {
    if (modules.none { it.symbol == symbol }) gameError(code, "Ship ${this.symbol} has no ${readable(symbol).lowercase()}")
}

private fun effortCooldown(mounts: List<Mount>) = COOLDOWN_BASE + COOLDOWN_PER_POWER * mounts.sumOf { it.requirements.power }

private fun deposits(
    waypoint: Waypoint,
    code: Int = 4205,
): List<String> =
    waypoint.traits.flatMap { Catalog.deposits[it.symbol].orEmpty() }.ifEmpty {
        gameError(code, "Waypoint ${waypoint.symbol} has no deposits")
    }

fun Turn.survey(ship: Ship): Pair<Ship, List<Survey>> {
    ship.requireArrived()
    if (ship.nav.status != NavStatus.IN_ORBIT) gameError(4223, "Ship ${ship.symbol} must be in orbit to survey")
    ship.requireReady()
    val surveyors = ship.requireMount("SURVEYOR", 4240)
    val waypoint = waypoint(ship.nav.waypointSymbol)
    val goods = deposits(waypoint, 4222)
    all(Kinds.survey).filterValues { it.survey.expiration <= now }.keys.forEach { remove(Kinds.survey, it) }
    val surveys =
        List(surveyors.sumOf { it.strength }) {
            val signature = "${waypoint.symbol}-${random.nextInt(0x100000, 0xFFFFFF).toString(16).uppercase()}"
            val size = SURVEY_USES.keys.random(random)
            val lifetime = scaled(SURVEY_LIFETIME.random(random).minutes.toDouble(DurationUnit.SECONDS))
            val found = List(random.nextInt(3, 8)) { Symbol(goods.random(random)) }
            Survey(signature, waypoint.symbol, found, now + lifetime, size)
                .also { put(Kinds.survey, signature, SurveyRecord(it, SURVEY_USES.getValue(size))) }
        }
    return save(ship.copy(cooldown = cooldown(ship, effortCooldown(surveyors)))) to surveys
}

fun Turn.extract(
    ship: Ship,
    survey: Survey?,
): Extracted {
    ship.requireOrbit()
    ship.requireReady()
    val lasers = ship.requireMount("MINING_LASER", 4243)
    ship.requireModule("MODULE_MINERAL_PROCESSOR_I", 4242)
    if (ship.freeSpace == 0) gameError(4228, "The cargo hold of ship ${ship.symbol} is full")
    val record = checkNotNull(find(Kinds.waypoint, ship.nav.waypointSymbol))
    val goods = if (survey == null) deposits(record.waypoint) else useSurvey(survey, record.waypoint.symbol)
    val stress = stress(record)
    val limit = record.waypoint.miningLimit()
    if (stress >= limit) {
        gameError(4253, "Waypoint ${record.waypoint.symbol} is unstable and cannot be mined now", HttpStatusCode.Conflict)
    }
    val units = yieldOf(lasers, ship, LASER_YIELD)
    val good = goods.random(random)
    val modifiers = modifiers((stress + 1) / limit)
    put(Kinds.waypoint, record.waypoint.symbol, record.copy(stress = stress + 1, stressAt = now))
    val (strained, events) = strain(ship)
    val mined = save(strained.load(good, units).copy(cooldown = cooldown(ship, effortCooldown(lasers))))
    return Extracted(mined, Extraction(ship.symbol, Yield(good, units)), modifiers, events)
}

private fun Turn.yieldOf(
    mounts: List<Mount>,
    ship: Ship,
    share: ClosedFloatingPointRange<Double>,
): Int {
    val strength = mounts.sumOf { it.strength }
    return max(1, (strength * random.nextDouble(share.start, share.endInclusive)).roundToInt()).coerceAtMost(ship.freeSpace)
}

private fun Turn.stress(record: WaypointRecord): Double {
    val since = record.stressAt ?: return 0.0
    return record.stress * exp(-(now - since).toDouble(DurationUnit.MINUTES) * settings.timeScale)
}

private fun Waypoint.miningLimit() = if (type == "ENGINEERED_ASTEROID") ENGINEERED_LIMIT else ASTEROID_LIMIT

fun Turn.withModifiers(record: WaypointRecord): Waypoint =
    record.waypoint.copy(modifiers = modifiers(stress(record) / record.waypoint.miningLimit()))

private fun modifiers(load: Double): List<Trait> =
    when {
        load >= 1 -> listOf(described("UNSTABLE", "Modifier"))
        load >= WARNING_SHARE -> listOf(described("CRITICAL_LIMIT", "Modifier"))
        else -> emptyList()
    }

private fun Turn.useSurvey(
    survey: Survey,
    waypoint: String,
): List<String> {
    if (survey.symbol != waypoint) gameError(4270, "The survey belongs to ${survey.symbol}")
    if (survey.expiration <= now) gameError(4221, "The survey ${survey.signature} has expired")
    val record =
        find(Kinds.survey, survey.signature) ?: gameError(4224, "The survey ${survey.signature} is exhausted")
    if (record.survey != survey) gameError(4220, "The survey ${survey.signature} was changed")
    if (record.usesLeft <=
        1
    ) {
        remove(Kinds.survey, survey.signature)
    } else {
        put(Kinds.survey, survey.signature, record.copy(usesLeft = record.usesLeft - 1))
    }
    return survey.deposits.map { it.symbol }
}

fun Turn.siphon(ship: Ship): Extracted {
    ship.requireOrbit()
    ship.requireReady()
    val siphons = ship.requireMount("GAS_SIPHON", 4258)
    ship.requireModule("MODULE_GAS_PROCESSOR_I", 4257)
    if (waypoint(ship.nav.waypointSymbol).type != "GAS_GIANT") gameError(4259, "Gas can be siphoned only at a gas giant")
    if (ship.freeSpace == 0) gameError(4228, "The cargo hold of ship ${ship.symbol} is full")
    val gas = Yield(Catalog.gases.random(random), yieldOf(siphons, ship, SIPHON_YIELD))
    val (strained, events) = strain(ship)
    val filled = save(strained.load(gas.symbol, gas.units).copy(cooldown = cooldown(ship, effortCooldown(siphons))))
    return Extracted(filled, Extraction(ship.symbol, gas), emptyList(), events)
}

data class Refined(
    val ship: Ship,
    val produced: TradeUnits,
    val consumed: TradeUnits,
)

fun Turn.refine(
    ship: Ship,
    product: String,
): Refined {
    ship.requireArrived()
    ship.requireReady()
    val input = if (product == "FUEL") "HYDROCARBON" else "${product}_ORE"
    if (!Catalog.isGood(product) || !Catalog.isGood(input)) invalidInput("$product cannot be refined")
    val refinery = if (product == "FUEL") "MODULE_FUEL_REFINERY_I" else "MODULE_ORE_REFINERY_I"
    if (ship.modules.none { it.symbol == refinery }) gameError(4239, "Ship ${ship.symbol} needs the module $refinery")
    val refined = ship.unload(input, REFINE_INPUT).load(product, REFINE_OUTPUT)
    return Refined(
        save(refined.copy(cooldown = cooldown(ship, REFINE_COOLDOWN))),
        TradeUnits(product, REFINE_OUTPUT),
        TradeUnits(input, REFINE_INPUT),
    )
}
