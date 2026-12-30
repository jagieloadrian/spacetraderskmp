package com.anjo.spacetradersserver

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
private const val REFINE_COOLDOWN = 60
private const val STRESS_LIMIT = 100.0
private const val UNSTABLE_STRESS = 60.0
private const val STRESS_RECOVERY_PER_HOUR = 0.35
private const val STRESS_PER_UNIT = 0.08
private val SURVEY_LIFETIME = 20..60
private val SURVEY_USES = mapOf("SMALL" to 8, "MODERATE" to 20, "LARGE" to 45)

data class Extracted(
    val ship: Ship,
    val extraction: Extraction,
    val modifiers: List<Trait>,
)

private fun Ship.mounted(kind: String): List<Mount> = mounts.filter { it.symbol.startsWith("MOUNT_$kind") }

private fun Ship.requireMount(kind: String): List<Mount> =
    mounted(kind).ifEmpty { gameError(4227, "Ship $symbol has no ${readable(kind).lowercase()}") }

private fun effortCooldown(mounts: List<Mount>) = COOLDOWN_BASE + COOLDOWN_PER_POWER * mounts.sumOf { it.requirements.power }

private fun Turn.deposits(waypoint: Waypoint): List<String> =
    waypoint.traits.flatMap { Catalog.deposits[it.symbol].orEmpty() }.ifEmpty {
        gameError(4205, "Waypoint ${waypoint.symbol} has no deposits")
    }

fun Turn.survey(ship: Ship): Pair<Ship, List<Survey>> {
    ship.requireOrbit()
    ship.requireReady()
    val surveyors = ship.requireMount("SURVEYOR")
    val waypoint = waypoint(ship.nav.waypointSymbol)
    val goods = deposits(waypoint)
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
    val lasers = ship.requireMount("MINING_LASER")
    if (ship.freeSpace == 0) gameError(4228, "The cargo hold of ship ${ship.symbol} is full")
    val record = checkNotNull(find(Kinds.waypoint, ship.nav.waypointSymbol))
    val goods = if (survey == null) deposits(record.waypoint) else useSurvey(survey, record.waypoint.symbol)
    val stress = stress(record)
    if (stress >= STRESS_LIMIT) {
        gameError(4253, "Waypoint ${record.waypoint.symbol} is unstable and cannot be mined now", HttpStatusCode.Conflict)
    }
    val units = yieldOf(lasers, ship)
    val good = goods.random(random)
    val endless = record.waypoint.type == "ENGINEERED_ASTEROID"
    val modifiers = if (endless) emptyList() else modifiers(stress + units * STRESS_PER_UNIT)
    if (!endless) {
        val waypoint = record.waypoint.copy(modifiers = modifiers)
        put(Kinds.waypoint, waypoint.symbol, WaypointRecord(waypoint, stress + units * STRESS_PER_UNIT, now))
    }
    val mined = save(ship.load(good, units).copy(cooldown = cooldown(ship, effortCooldown(lasers))))
    return Extracted(mined, Extraction(ship.symbol, Yield(good, units)), modifiers)
}

private fun Turn.yieldOf(
    mounts: List<Mount>,
    ship: Ship,
): Int {
    val strength = mounts.sumOf { it.strength }
    return max(1, (strength * random.nextDouble(0.7, 1.4)).roundToInt()).coerceAtMost(ship.freeSpace)
}

private fun Turn.stress(record: WaypointRecord): Double {
    val since = record.stressAt ?: return 0.0
    return record.stress * exp(-(now - since).toDouble(DurationUnit.HOURS) * settings.timeScale * STRESS_RECOVERY_PER_HOUR)
}

private fun modifiers(stress: Double): List<Trait> =
    when {
        stress >= STRESS_LIMIT -> listOf(described("CRITICAL_LIMIT", "Modifier"))
        stress >= UNSTABLE_STRESS -> listOf(described("UNSTABLE", "Modifier"))
        else -> emptyList()
    }

private fun Turn.useSurvey(
    survey: Survey,
    waypoint: String,
): List<String> {
    if (survey.symbol != waypoint) gameError(4222, "The survey belongs to ${survey.symbol}")
    if (survey.expiration <= now) gameError(4221, "The survey ${survey.signature} has expired")
    val record =
        find(Kinds.survey, survey.signature) ?: gameError(4224, "The survey ${survey.signature} is exhausted", HttpStatusCode.Conflict)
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
    val siphons = ship.requireMount("GAS_SIPHON")
    if (waypoint(ship.nav.waypointSymbol).type != "GAS_GIANT") gameError(4232, "Gas can be siphoned only at a gas giant")
    if (ship.freeSpace == 0) gameError(4228, "The cargo hold of ship ${ship.symbol} is full")
    val gas = Yield(Catalog.gases.random(random), yieldOf(siphons, ship))
    val filled = save(ship.load(gas.symbol, gas.units).copy(cooldown = cooldown(ship, effortCooldown(siphons))))
    return Extracted(filled, Extraction(ship.symbol, gas), emptyList())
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
    val refinery = if (product == "FUEL") "MODULE_FUEL_REFINERY_I" else "MODULE_ORE_REFINERY_I"
    if (ship.modules.none { it.symbol == refinery }) gameError(4239, "Ship ${ship.symbol} needs the module $refinery")
    val input = if (product == "FUEL") "HYDROCARBON" else "${product}_ORE"
    if (!Catalog.isGood(product) || !Catalog.isGood(input)) gameError(422, "$product cannot be refined", UNPROCESSABLE)
    val refined = ship.unload(input, REFINE_INPUT).load(product, REFINE_OUTPUT)
    return Refined(
        save(refined.copy(cooldown = cooldown(ship, REFINE_COOLDOWN))),
        TradeUnits(product, REFINE_OUTPUT),
        TradeUnits(input, REFINE_INPUT),
    )
}
