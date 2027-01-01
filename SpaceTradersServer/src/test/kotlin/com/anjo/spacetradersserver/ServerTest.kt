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
