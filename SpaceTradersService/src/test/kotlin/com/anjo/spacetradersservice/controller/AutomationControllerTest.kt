package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.automation.ResetService
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.POST
import com.anjo.spacetradersservice.repository.AutomaticRegistrationRepository
import com.anjo.spacetradersservice.repository.MarketPriceRepository
import com.anjo.spacetradersservice.repository.RegisteredAgentRepository
import com.anjo.spacetradersservice.testutils.eventuallyInRealTime
import com.anjo.spacetradersservice.testutils.field
import com.anjo.spacetradersservice.testutils.mockExternalError
import com.anjo.spacetradersservice.testutils.mockExternalQuery
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.restassured.RestAssured.get
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import kotlin.time.Duration.Companion.seconds

class AutomationControllerTest : IntegrationTest() {
    @Autowired
    private lateinit var resetService: ResetService

    @Autowired
    private lateinit var registrations: AutomaticRegistrationRepository

    @Autowired
    private lateinit var agents: RegisteredAgentRepository

    @Autowired
    private lateinit var prices: MarketPriceRepository

    @BeforeEach
    fun clear() {
        registrations.deleteAll()
        prices.deleteAll()
        agents.deleteAll()
    }

    @Test
    fun `should show the bot only to its owner when it is started`() {
        // given
        testAgents.signIn()
        mockExternalQuery(mockServerClient, GET, "/my/ships/SHIP-1", "/jsonresponses/fleet/nonValidShipResponse.json")

        // when
        startBot("SHIP-1", "MINING")
            .then()
            .statusCode(200)
            .field("task") { it shouldBe "MINING" }
            .field("active") { it shouldBe true }

        // then
        get("/api/automation/bots").then().field("shipSymbol") { it shouldBe listOf("SHIP-1") }
        given().delete("/api/automation/bots/SHIP-1").then().statusCode(204)
        get("/api/automation/bots").then().field("") { it shouldBe emptyList<Any>() }
        startBot("SHIP-1", "TRADING").then().statusCode(200)
        testAgents.signIn()
        get("/api/automation/bots").then().field("") { it shouldBe emptyList<Any>() }
    }

    @Test
    fun `should not start a bot when the ship does not exist`() {
        // given
        testAgents.signIn()
        mockExternalError(mockServerClient, GET, "/my/ships/GHOST", 403, """{"error":{"code":403,"message":"No ship"}}""")

        // when
        startBot("GHOST", "MINING").then().statusCode(403)

        // then
        get("/api/automation/bots").then().field("") { it shouldBe emptyList<Any>() }
    }

    @Test
    fun `should not start a bot when the user has no agent`() {
        // when
        startBot("SHIP-1", "MINING").then().statusCode(404)

        // then
        get("/api/automation/bots").then().field("") { it shouldBe emptyList<Any>() }
    }

    @Test
    fun `should return 400 when the ship symbol is too long`() {
        // given
        testAgents.signIn()

        // when & then
        startBot("S".repeat(256), "MINING").then().statusCode(400)
    }

    @Test
    fun `should reject the request when the task is unknown`() {
        // given
        testAgents.signIn()

        // when & then
        startBot("SHIP-1", "DANCING").then().statusCode(400)
    }

    @Test
    fun `should register the agent again when the server was reset`() =
        runTest {
            // given
            testAgents.signIn()
            mockExternalQuery(mockServerClient, GET, "/my/agent", "/jsonresponses/agentResponse.json")
            mockExternalQuery(mockServerClient, GET, "/", "/jsonresponses/statusResponse.json")
            mockExternalQuery(mockServerClient, POST, "/register", "/jsonresponses/registerResponse.json")
            registrations.deleteAll()
            given()
                .put("/api/automation/registration")
                .then()
                .statusCode(200)
                .field("enabled") { it shouldBe true }
            val owner = registrations.findAll().single().ownerSub

            // when
            val beforeReset = agents.findAll().single { it.ownerSub == owner }
            resetService.registerMissingAgents()
            agents.findAll().single { it.ownerSub == owner }.id shouldBe beforeReset.id
            resetService.handleRejectedToken(owner)
            val afterReset = agents.findAll().single { it.ownerSub == owner }
            resetService.handleRejectedToken(owner)

            // then
            afterReset.id shouldNotBe beforeReset.id
            agents.findAll().single { it.ownerSub == owner }.id shouldBe afterReset.id
            given().delete("/api/automation/registration").then().statusCode(204)
            get("/api/automation/registration").then().field("enabled") { it shouldBe false }
        }

    @Test
    fun `should notice an early reset when no bot is running`() =
        runTest {
            // given
            testAgents.signIn()
            val old = agents.findAll().single()
            mockExternalError(mockServerClient, GET, "/my/agent", 401, """{"error":{"code":4113,"message":"Old token"}}""")
            mockExternalQuery(mockServerClient, GET, "/", "/jsonresponses/statusResponse.json")
            mockExternalQuery(mockServerClient, POST, "/register", "/jsonresponses/registerResponse.json")

            // when
            resetService.enable(old.ownerSub, "SYMBOL", "CULT")
            resetService.registerMissingAgents()

            // then
            agents.findAll().single().id shouldNotBe old.id
        }

    @Test
    fun `should keep the newest name when the registration is enabled twice`() =
        runTest {
            // given
            resetService.enable("twice", "FIRST", "CULT")

            // when
            resetService.enable("twice", "SECOND", "COSMIC")

            // then
            registrations.findAll().single { it.ownerSub == "twice" }.symbol shouldBe "SECOND"
        }

    @Test
    fun `should store one price per good when the market is read twice`() {
        // given
        val path = "/systems/X1-T/waypoints/X1-T-A1/market"
        mockExternalQuery(mockServerClient, GET, path, "/jsonresponses/system/systemMarketResponse.json")

        // when
        repeat(2) { get("/api/solar-system/X1-T/waypoints/X1-T-A1/market").then().statusCode(200) }

        // then
        prices.findAll().toList() shouldHaveSize 1
    }

    private fun startBot(
        ship: String,
        task: String,
    ) = given().contentType(ContentType.JSON).body("""{"task":"$task"}""").put("/api/automation/bots/$ship")
}
