package com.anjo.spacetradersserver

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.testcontainers.postgresql.PostgreSQLContainer
import kotlin.random.Random

class ServerTest {
    @Test
    fun `should keep the documents when the database is opened again`() =
        PostgreSQLContainer("postgres:17-alpine").use { postgres ->
            // given
            postgres.start()
            val settings = DatabaseSettings(postgres.jdbcUrl, postgres.username, postgres.password)
            val game = Settings(seed = 7, accountToken = ACCOUNT, systems = 10)

            // when & then
            runTest {
                val saved =
                    openDatabase(settings).use { source ->
                        val world = World(PostgresDocuments(source), game, MovableClock(), Random(1))
                        world.start()
                        world.play { register(RegisterRequest("TESTER", "COSMIC"), ACCOUNT) }
                        world.play { scrapOne() }
                        PostgresDocuments(source).load()
                    }
                openDatabase(settings).use { source ->
                    PostgresDocuments(source).load() shouldBe saved
                    val world = World(PostgresDocuments(source), game, MovableClock(), Random(1))
                    world.start()
                    world.play { fleet("TESTER") } shouldHaveSize 1
                }
            }
        }

    private fun Turn.scrapOne() = scrap(fleet("TESTER").last())

    @Test
    fun `should reset the universe and grant credits when the admin asks`() =
        testApplication {
            // given
            val settings = Settings(seed = 7, accountToken = ACCOUNT, adminToken = ADMIN, systems = 10)
            val world = World(MemoryDocuments(), settings, MovableClock(), Random(1))
            application { gameModule(world, settings) }
            world.play { register(RegisterRequest("TESTER", "COSMIC"), ACCOUNT) }

            // when & then
            client.post("/admin/reset").status shouldBe HttpStatusCode.Unauthorized
            client
                .post("/admin/agents/TESTER/credits") {
                    header("Authorization", "Bearer $ADMIN")
                    setBody("""{"credits":500}""")
                }.bodyAsText() shouldContain "175500"
            client.post("/admin/reset?seed=9") { header("Authorization", "Bearer $ADMIN") }.status shouldBe HttpStatusCode.OK
            world.play { all(Kinds.agent).values } shouldHaveSize 0
        }

    @Test
    fun `should answer with the error body when the route is unknown`() =
        testApplication {
            // given
            val settings = Settings(seed = 7, accountToken = ACCOUNT, systems = 10)
            application { gameModule(World(MemoryDocuments(), settings, MovableClock(), Random(1)), settings) }

            // when & then
            client.get("/v2/nothing").bodyAsText() shouldContain """"code":404"""
            client.post("/admin/reset").status shouldBe HttpStatusCode.NotFound
            client.get("/health/ready").status shouldBe HttpStatusCode.OK
            client.get("/metrics").bodyAsText() shouldContain "jvm"
        }

    @Test
    fun `should not be ready when the database is gone`() =
        testApplication {
            // given
            val settings = Settings(seed = 7, accountToken = ACCOUNT, systems = 10)
            val store = MemoryDocuments()
            application { gameModule(World(store, settings, MovableClock(), Random(1)), settings) }
            client.get("/health/ready").status shouldBe HttpStatusCode.OK

            // when
            store.isAvailable = false

            // then
            client.get("/health/ready").status shouldBe HttpStatusCode.ServiceUnavailable
            client.get("/health/live").status shouldBe HttpStatusCode.OK
        }

    @Test
    fun `should use the stored progress when a save failed`() {
        // given
        val store = MemoryDocuments()
        playing(store = store) {
            register()
            val before = get("/my/agent").text
            val drone = arrayOf("shipType" to "SHIP_PROBE", "waypointSymbol" to probeYard())
            val saved = store.saved.toMap()

            // when
            store.isAvailable = false
            val lost = post("/my/ships", *drone)
            store.isAvailable = true

            // then
            lost.status shouldBe 500
            get("/my/agent").text shouldBe before

            // when
            store.saved += DocumentKey("agent", "TESTER") to saved.getValue(DocumentKey("agent", "TESTER")).replace("175000", "1000")
            store.isAvailable = false
            post("/my/ships", *drone).status shouldBe 500
            store.isAvailable = true

            // then
            get("/my/agent").text shouldContain "1000"
        }
    }

    private suspend fun TestGame.probeYard(): String {
        val yard = world.play { all(Kinds.shipyard).entries.first { "SHIP_PROBE" in it.value.types }.key }
        place("TESTER-1", yard)
        return yard
    }

    @Test
    fun `should refuse the body when it is larger than any request of the game`() =
        playing {
            // given
            val body = """{"symbol":"TESTER","faction":"COSMIC","padding":"${"x".repeat(100_000)}"}"""

            // when
            val reply = call("POST", "/register", body = body, bearer = ACCOUNT)

            // then
            reply.status shouldBe 422
        }

    @Test
    fun `should not find the waypoint when the system is another one`() =
        playing {
            // given
            register()
            val symbol = world.play { all(Kinds.market).keys.first() }

            // when & then
            listOf("", "/market", "/construction").forEach { get("/systems/X1-NOPE/waypoints/$symbol$it").status shouldBe 404 }
            get("/systems/${symbol.systemOf()}/waypoints/$symbol/market").status shouldBe 200
        }

    @Test
    fun `should describe the running universe when the settings changed after a restart`() {
        // given
        val store = MemoryDocuments()
        val first = Settings(seed = 7, accountToken = ACCOUNT, systems = 10)
        playing(first, store) { get("/").status shouldBe 200 }

        // when
        playing(first.copy(systems = 20, resetInterval = first.resetInterval * 2), store) {
            val status = get("/").text

            // then
            status shouldContain """"systems":10"""
            status shouldContain "every ${first.resetInterval}"
        }
    }

    @Test
    fun `should refuse the configuration when it asks for more systems than there are names`() {
        // given
        val valid =
            arrayOf(
                "database.url" to "url",
                "database.username" to "user",
                "database.password" to "password",
                "game.accountToken" to ACCOUNT,
                "game.seed" to "1",
                "game.timeScale" to "1",
                "game.resetDays" to "7",
            )

        // when & then
        loadAppConfig(MapApplicationConfig(*valid, "game.systems" to "50")).game.systems shouldBe 50
        shouldThrow<IllegalStateException> { loadAppConfig(MapApplicationConfig(*valid, "game.systems" to "70000")) }
            .message shouldBe "Invalid configuration: game.systems is not valid"
    }

    @Test
    fun `should list every problem when the configuration is wrong`() {
        // when
        val problems =
            shouldThrow<IllegalStateException> {
                loadAppConfig(
                    MapApplicationConfig(
                        "game.seed" to "x",
                        "game.systems" to "3",
                        "game.timeScale" to "0",
                        "game.resetDays" to "-1",
                    ),
                )
            }.message.orEmpty()

        // then
        listOf("database.url", "game.accountToken", "game.seed", "game.systems", "game.timeScale", "game.resetDays").forEach {
            problems shouldContain
                it
        }
    }
}
