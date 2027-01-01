package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.apis.SystemsApi
import com.anjo.spacetradersservice.generated.models.Market
import com.anjo.spacetradersservice.generated.models.Waypoint
import com.anjo.spacetradersservice.generated.models.WaypointTraitSymbol
import com.anjo.spacetradersservice.generated.models.WaypointType
import com.anjo.spacetradersservice.utils.Constants.MAX_PAGE_SIZE
import com.anjo.spacetradersservice.utils.systemOf
import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.stereotype.Component
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.hypot
import kotlin.time.Duration.Companion.hours

private val LIFETIME = 6.hours

class TradingPost(
    val waypoint: Waypoint,
    market: Market,
) {
    val exports = market.exports.map { it.symbol.value }.toSet()
    val imports = market.imports.map { it.symbol.value }.toSet()
    val exchange = market.exchange.map { it.symbol.value }.toSet()

    fun trades(good: String) = good in exports || good in imports || good in exchange

    fun sells(good: String) = good in exports || good in exchange
}

class SystemMap(
    val waypoints: List<Waypoint>,
    val posts: List<TradingPost>,
) {
    val gate: Waypoint? = waypoints.firstOrNull { it.type == WaypointType.JUMP_GATE }

    val uncharted: List<String> =
        waypoints
            .filter { it.type !in ASTEROIDS && it.traits.any { trait -> trait.symbol == WaypointTraitSymbol.UNCHARTED } }
            .map { it.symbol }

    fun waypoint(symbol: String): Waypoint? = waypoints.firstOrNull { it.symbol == symbol }

    fun post(symbol: String): TradingPost? = posts.firstOrNull { it.waypoint.symbol == symbol }

    fun distance(
        from: String,
        to: String,
    ): Double {
        val start = waypoint(from) ?: return 0.0
        val end = waypoint(to) ?: return 0.0
        return hypot((start.x - end.x).toDouble(), (start.y - end.y).toDouble())
    }
}

@Component
class SystemAtlas(
    private val systemsApi: SystemsApi,
) {
    private val systems = ConcurrentHashMap<String, Cached<SystemMap>>()
    private val gates = ConcurrentHashMap<String, Cached<List<String>>>()

    suspend fun map(systemSymbol: String): SystemMap =
        systems.computeIfAbsent(systemSymbol) { Cached(LIFETIME) }.get { fetch(systemSymbol) }

    suspend fun connections(gate: String): List<String> =
        gates.computeIfAbsent(gate) { Cached(LIFETIME) }.get {
            systemsApi
                .getJumpGate(systemOf(gate), gate)
                .awaitSingle()
                .data.connections
        }

    fun forget(systemSymbol: String) {
        systems.remove(systemSymbol)
    }

    fun clear() {
        systems.clear()
        gates.clear()
    }

    private suspend fun fetch(systemSymbol: String): SystemMap {
        val waypoints = mutableListOf<Waypoint>()
        var page = 1
        do {
            val response = systemsApi.getSystemWaypoints(systemSymbol, page++, MAX_PAGE_SIZE).awaitSingle()
            waypoints += response.data
        } while (response.data.isNotEmpty() && waypoints.size < response.meta.total)
        val posts =
            waypoints
                .filter { waypoint -> waypoint.traits.any { it.symbol == WaypointTraitSymbol.MARKETPLACE } }
                .map { TradingPost(it, systemsApi.getMarket(systemSymbol, it.symbol).awaitSingle().data) }
        return SystemMap(waypoints, posts)
    }
}
