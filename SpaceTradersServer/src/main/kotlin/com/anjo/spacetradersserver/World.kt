package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Agent
import com.anjo.spacetradersserver.model.Construction
import com.anjo.spacetradersserver.model.Contract
import com.anjo.spacetradersserver.model.Faction
import com.anjo.spacetradersserver.model.JumpGate
import com.anjo.spacetradersserver.model.MarketTransaction
import com.anjo.spacetradersserver.model.Ship
import com.anjo.spacetradersserver.model.ShipyardTransaction
import com.anjo.spacetradersserver.model.StarSystem
import com.anjo.spacetradersserver.model.Survey
import com.anjo.spacetradersserver.model.TradeType
import com.anjo.spacetradersserver.model.Waypoint
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Instant

val gameJson =
    Json {
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
    }

@Serializable
data class Game(
    val resetId: String,
    val startedAt: Instant,
    val nextReset: Instant,
    val factions: List<Faction>,
)

@Serializable
data class AgentRecord(
    val agent: Agent,
    val tokenHash: String,
    val shipsBuilt: Int = 0,
    val charts: Int = 0,
)

@Serializable
data class ContractRecord(
    val owner: String,
    val contract: Contract,
)

@Serializable
data class WaypointRecord(
    val waypoint: Waypoint,
    val stress: Double = 0.0,
    val stressAt: Instant? = null,
)

@Serializable
data class GoodState(
    val symbol: String,
    val type: TradeType,
    val quality: Double,
    val supply: Double,
    val updatedAt: Instant,
)

@Serializable
data class MarketRecord(
    val goods: List<GoodState>,
    val transactions: List<MarketTransaction> = emptyList(),
)

@Serializable
data class ShipyardRecord(
    val types: List<String>,
    val transactions: List<ShipyardTransaction> = emptyList(),
)

@Serializable
data class SurveyRecord(
    val survey: Survey,
    val usesLeft: Int,
)

class Kind<T : Any>(
    val name: String,
    val serializer: KSerializer<T>,
)

object Kinds {
    val game = kind<Game>("game")
    val agent = kind<AgentRecord>("agent")
    val ship = kind<Ship>("ship")
    val contract = kind<ContractRecord>("contract")
    val system = kind<StarSystem>("system")
    val waypoint = kind<WaypointRecord>("waypoint")
    val market = kind<MarketRecord>("market")
    val shipyard = kind<ShipyardRecord>("shipyard")
    val gate = kind<JumpGate>("gate")
    val construction = kind<Construction>("construction")
    val survey = kind<SurveyRecord>("survey")
    val all = listOf(game, agent, ship, contract, system, waypoint, market, shipyard, gate, construction, survey).associateBy { it.name }

    private inline fun <reified T : Any> kind(name: String) = Kind<T>(name, serializer<T>())
}

data class DocumentKey(
    val kind: String,
    val id: String,
)

interface DocumentStore {
    suspend fun checkConnection()

    suspend fun load(): Map<DocumentKey, String>

    suspend fun save(
        changed: Map<DocumentKey, String>,
        removed: Set<DocumentKey>,
    )
}

class World(
    private val store: DocumentStore,
    private val settings: Settings,
    private val clock: Clock,
    private val random: Random,
) {
    private val mutex = Mutex()
    private val documents = LinkedHashMap<DocumentKey, Any>()
    private var isCurrent = false

    suspend fun start() = mutex.withLock { load() }

    private suspend fun load() {
        val stored = store.load().mapValues { (key, json) -> gameJson.decodeFromString(Kinds.all.getValue(key.kind).serializer, json) }
        documents.clear()
        documents.putAll(stored)
        isCurrent = true
    }

    suspend fun checkStore() = store.checkConnection()

    suspend fun <R> play(block: Turn.() -> R): R =
        mutex.withLock {
            if (!isCurrent) load()
            commit(nextTurn().apply { resetWhenDue() })
            val turn = nextTurn()
            turn.block().also { commit(turn) }
        }

    private fun nextTurn() = Turn(documents, Instant.fromEpochMilliseconds(clock.now().toEpochMilliseconds()), settings, random)

    private suspend fun commit(turn: Turn) {
        if (turn.changes.isEmpty()) return
        val changed = turn.changes.filterValues { it != null }.mapValues { (key, value) -> encode(key, checkNotNull(value)) }
        val removed = turn.changes.filterValues { it == null }.keys
        withContext(NonCancellable) {
            isCurrent = false
            store.save(changed, removed)
            turn.changes.forEach { (key, value) -> if (value == null) documents.remove(key) else documents[key] = value }
            isCurrent = true
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun encode(
        key: DocumentKey,
        value: Any,
    ) = gameJson.encodeToString(Kinds.all.getValue(key.kind).serializer as KSerializer<Any>, value)
}

class Turn(
    private val documents: Map<DocumentKey, Any>,
    val now: Instant,
    val settings: Settings,
    val random: Random,
) {
    val changes = LinkedHashMap<DocumentKey, Any?>()

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> find(
        kind: Kind<T>,
        id: String,
    ): T? {
        val key = DocumentKey(kind.name, id)
        return (if (key in changes) changes[key] else documents[key]) as T?
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> all(kind: Kind<T>): Map<String, T> {
        val found = LinkedHashMap<String, T>()
        documents.forEach { (key, value) -> if (key.kind == kind.name) found[key.id] = value as T }
        changes.forEach { (key, value) ->
            if (key.kind == kind.name) {
                if (value == null) {
                    found.remove(key.id)
                } else {
                    found[key.id] = value as T
                }
            }
        }
        return found
    }

    fun <T : Any> put(
        kind: Kind<T>,
        id: String,
        value: T,
    ) {
        changes[DocumentKey(kind.name, id)] = value
    }

    fun <T : Any> remove(
        kind: Kind<T>,
        id: String,
    ) {
        changes[DocumentKey(kind.name, id)] = null
    }

    fun removeAll() {
        changes.clear()
        documents.keys.forEach { changes[it] = null }
    }
}
