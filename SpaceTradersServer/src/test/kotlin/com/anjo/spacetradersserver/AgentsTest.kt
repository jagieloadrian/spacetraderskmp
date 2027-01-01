package com.anjo.spacetradersserver

import com.anjo.spacetradersserver.model.Agent
import com.anjo.spacetradersserver.model.Contract
import com.anjo.spacetradersserver.model.Faction
import com.anjo.spacetradersserver.model.Meta
import com.anjo.spacetradersserver.model.NavStatus
import com.anjo.spacetradersserver.model.Ship
import com.anjo.spacetradersserver.model.StarSystem
import com.anjo.spacetradersserver.model.TradeType
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.time.Duration.Companion.days

class AgentsTest {
    @Test
    fun `should give credits, two ships and a contract when an agent registers`() =
        playing {
            // when
            val reply = register("tester")

            // then
            reply.read<Agent>("agent") shouldBe get("/my/agent").read<Agent>()
            reply.read<Agent>("agent").credits shouldBe 175_000
            reply.read<List<Ship>>("ships").map { it.registration.role } shouldContainExactly listOf("COMMAND", "SATELLITE")
            get("/my/contracts").read<List<Contract>>() shouldHaveSize 1
        }

    @Test
    fun `should reject the registration when the request is wrong`() =
        playing {
            // given
            register()

            // then
            call("POST", "/register", "symbol" to "OTHER", "faction" to "COSMIC", bearer = "wrong").status shouldBe 401
            call("POST", "/register", "symbol" to "OTHER", "faction" to "COSMIC", bearer = null).status shouldBe 401
            call("POST", "/register", "symbol" to "TESTER", "faction" to "COSMIC", bearer = ACCOUNT).errorCode shouldBe 4111
            call("POST", "/register", "symbol" to "ab", "faction" to "COSMIC", bearer = ACCOUNT).status shouldBe 422
            call("POST", "/register", "symbol" to "OTHER", "faction" to "NOBODY", bearer = ACCOUNT).status shouldBe 422
            call("POST", "/register", bearer = ACCOUNT).status shouldBe 422
        }

    @Test
    fun `should hide the ships when they belong to another agent`() =
        playing {
            // given
            register()

            // when
            register("OTHER")

            // then
            get("/my/ships/TESTER-1").status shouldBe 403
            get("/my/ships").read<List<Ship>>().map { it.symbol } shouldContainExactly listOf("OTHER-1", "OTHER-2")
        }

    @Test
    fun `should refuse the old token when the server resets`() =
        playing {
            // given
            register()
            val before = home()
            val oldReset = world.play { game.resetId }

            // when
            clock.advance(8.days)

            // then
            get("/my/agent").errorCode shouldBe 4113
            token = null
            world.play { game.resetId } shouldNotBe oldReset
            get("/agents").read<List<Agent>>() shouldHaveSize 0
            register()
            home() shouldNotBe before
        }

    @Test
    fun `should save the reset when the first request after it is refused`() {
        // given
        val store = MemoryDocuments()
        playing(store = store) {
            register()
            val oldReset = world.play { game.resetId }
            clock.advance(8.days)

            // when
            get("/my/agent").errorCode shouldBe 4113

            // then
            val restarted = World(store, Settings(seed = 7, accountToken = ACCOUNT, systems = 20), MovableClock(), Random(1))
            restarted.start()
            restarted.play { game.resetId } shouldNotBe oldReset
        }
    }

    @Test
    fun `should keep the game when the server restarts`() {
        // given
        val store = MemoryDocuments()
        var token: String? = null

        // when & then
        playing(store = store) {
            register()
            post("/my/ships/TESTER-1/orbit").status shouldBe 200
            token = this.token
            store.saved.values.forEach { it shouldNotContain checkNotNull(token) }
        }
        playing(store = store) {
            this.token = token
            ship("TESTER-1").nav.status shouldBe NavStatus.IN_ORBIT
        }
    }

    @Test
    fun `should build the same universe when the seed is the same`() {
        // given
        val now = MovableClock().now()

        // when
        val first = generateUniverse(3, 30, now)
        val second = generateUniverse(3, 30, now)

        // then
        first.waypoints shouldBe second.waypoints
        first.gates shouldBe second.gates
        first.waypoints shouldNotBe generateUniverse(4, 30, now).waypoints
    }

    @Test
    fun `should make every system playable when the seed changes`() {
        // when & then
        repeat(200) { seed ->
            val universe = generateUniverse(seed.toLong(), 20, MovableClock().now())
            val symbols = universe.waypoints.map { it.symbol }
            symbols.toSet() shouldHaveSize symbols.size
            val gates = universe.gates.associate { it.symbol to it.connections }
            val reached = mutableSetOf(gates.keys.first())
            repeat(gates.size) { reached += reached.flatMap { gates.getValue(it) } }
            reached shouldBe gates.keys
            universe.factions.forEach { faction ->
                val home = checkNotNull(faction.headquarters).systemOf()
                val sold = universe.shipyards.filterKeys { it.startsWith("$home-") }.flatMap { it.value.types }
                sold.toSet() shouldBe Catalog.ships.keys
                val offers = universe.markets.filterKeys { it.startsWith("$home-") }.flatMap { (_, market) -> market.goods }
                offers.count { it.type == TradeType.EXPORT && it.symbol == "IRON" }.toLong() shouldBeGreaterThan 0
                offers.count { it.type == TradeType.IMPORT && it.symbol == "IRON_ORE" }.toLong() shouldBeGreaterThan 0
            }
        }
    }

    @Test
    fun `should split the list into pages when a limit is given`() =
        playing {
            // when
            val first = get("/systems?limit=12&page=1")
            val second = get("/systems?limit=12&page=2")

            // then
            first.read<List<StarSystem>>() shouldHaveSize 12
            second.read<List<StarSystem>>() shouldHaveSize 8
            gameJson.decodeFromString<Meta>(second.json.getValue("meta").toString()) shouldBe Meta(20, 2, 12)
            get("/systems?limit=21").status shouldBe 422
            get("/systems?page=0").status shouldBe 422
            get("/systems?page=2147483647").read<List<StarSystem>>() shouldHaveSize 0
        }

    @Test
    fun `should show the current description when the universe was saved with an old one`() =
        playing {
            // given
            world.play {
                val old = game.factions.map { it.copy(description = "Old text") }
                put(Kinds.game, GAME_ID, game.copy(factions = old))
            }

            // then
            get("/factions").read<List<Faction>>().map { it.description }.toSet() shouldHaveSize 5
            get("/factions/VOID").read<Faction>().description shouldContain "Nomads"
        }
}
