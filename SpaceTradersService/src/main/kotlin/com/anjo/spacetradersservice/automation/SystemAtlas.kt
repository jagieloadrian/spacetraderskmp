package com.anjo.spacetradersservice.automation

import com.anjo.spacetradersservice.generated.apis.SystemsApi
import com.anjo.spacetradersservice.generated.models.Market
import com.anjo.spacetradersservice.generated.models.Waypoint
import com.anjo.spacetradersservice.generated.models.WaypointTraitSymbol
import com.anjo.spacetradersservice.generated.models.WaypointType
import com.anjo.spacetradersservice.utils.Constants.MAX_PAGE_SIZE
import com.anjo.spacetradersservice.utils.systemOf
import kotlinx.coroutines.reactor.awaitSingle
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.springframework.stereotype.Component
import kotlin.math.hypot
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration.Companion.hours
import kotlin.time.TimeSource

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
    private class Entry(
        val map: SystemMap,
        val createdAt: ComparableTimeMark,
    )

    private val loading = Mutex()
    private val systems = mutableMapOf<String, Entry>()

    suspend fun map(systemSymbol: String): SystemMap =
        loading.withLock {
            systems[systemSymbol]?.takeIf { it.createdAt.elapsedNow() < LIFETIME }?.map
                ?: fetch(systemSymbol).also { systems[systemSymbol] = Entry(it, TimeSource.Monotonic.markNow()) }
        }

    suspend fun connections(gate: String): List<String> =
        systemsApi
            .getJumpGate(systemOf(gate), gate)
            .awaitSingle()
            .data.connections

    suspend fun forget(systemSymbol: String) {
        loading.withLock { systems.remove(systemSymbol) }
    }

    suspend fun clear() = loading.withLock { systems.clear() }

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
