package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Agent
import com.anjo.spacetradersserver.model.Contract
import com.anjo.spacetradersserver.model.Faction
import com.anjo.spacetradersserver.model.NavStatus
import com.anjo.spacetradersserver.model.Ship
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

private const val TOKEN_BYTES = 32
const val GAME_ID = "current"
private const val TOKEN_PREFIX = "agent-"
private const val FIRST_PURCHASE = "SHIP_MINING_DRONE"
private val CALLSIGN = Regex("[A-Z0-9_-]{3,14}")

@Serializable
data class RegisterRequest(
    val symbol: String,
    val faction: String,
)

data class Registered(
    val agent: Agent,
    val contract: Contract,
    val faction: Faction,
    val ships: List<Ship>,
    val token: String,
)

val Turn.game: Game get() = checkNotNull(find(Kinds.game, GAME_ID))

fun Turn.resetWhenDue() {
    val current = find(Kinds.game, GAME_ID)
    if (current == null || current.nextReset <= now) reset(settings.seed + (current?.resetNumber() ?: 0))
}

fun Turn.reset(seed: Long) {
    val number = (find(Kinds.game, GAME_ID)?.resetNumber() ?: 0) + 1
    removeAll()
    val universe = generateUniverse(seed, settings.systems, now)
    put(Kinds.game, GAME_ID, Game("$number", now, now + settings.resetInterval, universe.factions))
    universe.systems.forEach { put(Kinds.system, it.symbol, it) }
    universe.waypoints.forEach { put(Kinds.waypoint, it.symbol, WaypointRecord(it)) }
    universe.markets.forEach { (symbol, market) -> put(Kinds.market, symbol, market) }
    universe.shipyards.forEach { (symbol, shipyard) -> put(Kinds.shipyard, symbol, shipyard) }
    universe.gates.forEach { put(Kinds.gate, it.symbol, it) }
    universe.constructions.forEach { put(Kinds.construction, it.symbol, it) }
}

private fun Game.resetNumber() = resetId.toLong()

fun Turn.register(
    request: RegisterRequest,
    accountToken: String?,
): Registered {
    when {
        accountToken == null -> unauthorized(4103, "An account token is required")
        accountToken.startsWith(TOKEN_PREFIX) -> unauthorized(4105, "The registration needs an account token, an agent token was given")
        !sameSecret(accountToken, settings.accountToken) -> unauthorized(4100, "The account token is not valid")
    }
    val symbol = request.symbol.uppercase()
    if (!CALLSIGN.matches(symbol)) invalidInput("The symbol needs 3 to 14 letters, digits, hyphens or underscores")
    if (find(Kinds.agent, symbol) != null) gameError(4111, "Agent $symbol already exists", HttpStatusCode.Conflict)
    val faction =
        game.factions.firstOrNull { it.symbol == request.faction }
            ?: invalidInput("Faction ${request.faction} does not recruit agents")
    val headquarters = checkNotNull(faction.headquarters)
    val token = newToken()
    save(AgentRecord(Agent(symbol, headquarters, settings.startingCredits, faction.symbol, 0), hash(token)))
    val command = buildShip(symbol, "SHIP_COMMAND_FRIGATE", headquarters, NavStatus.DOCKED)
    val yard =
        system(command.nav.systemSymbol).waypoints.first { find(Kinds.shipyard, it.symbol)?.types.orEmpty().contains(FIRST_PURCHASE) }
    val probe = buildShip(symbol, "SHIP_PROBE", yard.symbol, NavStatus.DOCKED)
    return Registered(agent(symbol).agent, offerContract(symbol, command), faction, listOf(command, probe), token)
}

private fun Turn.newToken(): String {
    val secret = ByteArray(TOKEN_BYTES).also(SecureRandom()::nextBytes)
    return "$TOKEN_PREFIX${game.resetId}.${Base64.getUrlEncoder().withoutPadding().encodeToString(secret)}"
}

fun Turn.authenticate(token: String?): String {
    if (token == null) unauthorized(4103, "An agent token is required")
    if (!token.startsWith(TOKEN_PREFIX)) unauthorized(4100, "The token could not be read")
    if (!token.startsWith("$TOKEN_PREFIX${game.resetId}.")) unauthorized(4113, "The token belongs to an earlier server reset")
    val hash = hash(token)
    return all(Kinds.agent)
        .values
        .firstOrNull { it.tokenHash == hash }
        ?.agent
        ?.symbol
        ?: unauthorized(4104, "The token is not valid")
}

private fun unauthorized(
    code: Int,
    message: String,
): Nothing = gameError(code, message, HttpStatusCode.Unauthorized)

fun Turn.agent(symbol: String): AgentRecord = find(Kinds.agent, symbol) ?: notFound("Agent $symbol")

fun Turn.save(record: AgentRecord) = put(Kinds.agent, record.agent.symbol, record)

fun Turn.pay(
    symbol: String,
    amount: Int,
    code: Int = 4600,
): Agent {
    val record = agent(symbol)
    if (record.agent.credits < amount) gameError(code, "Agent $symbol has ${record.agent.credits} credits, $amount are needed")
    return record.agent.copy(credits = record.agent.credits - amount).also { save(record.copy(agent = it)) }
}

fun Turn.earn(
    symbol: String,
    amount: Int,
): Agent = pay(symbol, -amount)

fun sameSecret(
    given: String?,
    expected: String,
) = given != null && expected.isNotBlank() && MessageDigest.isEqual(given.toByteArray(), expected.toByteArray())

private fun hash(token: String): String =
    Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(token.toByteArray()))
