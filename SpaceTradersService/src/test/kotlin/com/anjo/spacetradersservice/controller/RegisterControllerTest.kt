package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.POST
import com.anjo.spacetradersservice.generated.models.FactionSymbol
import com.anjo.spacetradersservice.generated.models.RegisterRequest
import com.anjo.spacetradersservice.repository.RegisteredAgentRepository
import com.anjo.spacetradersservice.service.TokenCipher
import com.anjo.spacetradersservice.testutils.Mapper
import com.anjo.spacetradersservice.testutils.mockExternalError
import com.anjo.spacetradersservice.testutils.mockExternalQuery
import com.anjo.spacetradersservice.testutils.mockExternalQueryWithAuth
import com.anjo.spacetradersservice.testutils.verifyMockServerRequest
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.`is`
import org.hamcrest.CoreMatchers.nullValue
import org.junit.jupiter.api.BeforeEach
import org.mockserver.matchers.MatchType
import org.mockserver.model.HttpRequest.request
import org.mockserver.model.JsonBody.json
import org.mockserver.verify.VerificationTimes
import org.springframework.beans.factory.annotation.Autowired
import java.time.Instant
import kotlin.test.Test

class RegisterControllerTest : IntegrationTest() {
    @Autowired
    private lateinit var registeredAgentRepository: RegisteredAgentRepository

    @Autowired
    private lateinit var tokenCipher: TokenCipher

    @BeforeEach
    fun removeAgents() {
        registeredAgentRepository.deleteAll()
    }

    @Test
    fun `given mockResponse when call api register then return AgentResponse`(): Unit =
        runTest {
            // given
            val path = "/register"
            val requestBody = RegisterRequest(faction = FactionSymbol.CULT, "symbol", "email@example.com")
            val jsonRequestBody = Mapper.writeAsString(requestBody)

            mockExternalQuery(mockServerClient, GET, "/", "/jsonresponses/statusResponse.json")
            mockExternalQueryWithAuth(mockServerClient, "account-token", POST, path, "/jsonresponses/registerResponse.json")

            // when
            given()
                .contentType(ContentType.JSON)
                .body(jsonRequestBody)
                .post("/api/register")
                .then()
                .statusCode(200)
                .body("agent.symbol", `is`("string"))
                .body("ships.size()", `is`(1))
                .body("token", nullValue())

            // then
            mockServerClient.verifyMockServerRequest(POST.name, path, 1)
            val saved = registeredAgentRepository.findAll().single()
            saved.resetDate shouldBe Instant.parse("2999-01-02T15:00:00Z")
            saved.encryptedToken shouldNotContain "string"
            tokenCipher.decrypt(saved.encryptedToken) shouldBe "string"
        }

    @Test
    fun `given bad resetDate when call api register then return 400`() {
        // given
        val path = "/register"
        val requestBody = RegisterRequest(faction = FactionSymbol.CULT, "symbol", "email@example.com")
        val jsonRequestBody = Mapper.writeAsString(requestBody)

        mockExternalQuery(mockServerClient, GET, "/", "/jsonresponses/pastResetStatusResponse.json")

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .post("/api/register")
            .then()
            .statusCode(400)
            .body("errorMessage", `is`("Non valid resetDate"))

        // then

        mockServerClient.verifyMockServerRequest(POST.name, path, 0)
        registeredAgentRepository.findAll() shouldHaveSize 0
    }

    @Test
    fun `should return 409 when the user already has an agent`() {
        // given
        testAgents.signIn()
        mockExternalQuery(mockServerClient, GET, "/my/agent", "/jsonresponses/agentResponse.json")

        // when & then
        given()
            .contentType(ContentType.JSON)
            .body("""{"symbol": "SYMBOL", "faction": "CULT"}""")
            .post("/api/register")
            .then()
            .statusCode(409)
        mockServerClient.verifyMockServerRequest(POST.name, "/register", 0)
    }

    @Test
    fun `should register again when the server was reset earlier than announced`() {
        // given
        testAgents.signIn()
        mockExternalError(mockServerClient, GET, "/my/agent", 401, """{"error":{"code":4113,"message":"Old token"}}""")
        mockExternalQuery(mockServerClient, GET, "/", "/jsonresponses/statusResponse.json")
        mockExternalQuery(mockServerClient, POST, "/register", "/jsonresponses/registerResponse.json")

        // when & then
        given()
            .contentType(ContentType.JSON)
            .body("""{"symbol": "SYMBOL", "faction": "CULT"}""")
            .post("/api/register")
            .then()
            .statusCode(200)
        registeredAgentRepository.findAll() shouldHaveSize 1
    }

    @Test
    fun `should leave out the email when the player gives none`() {
        // given
        mockExternalQuery(mockServerClient, GET, "/", "/jsonresponses/statusResponse.json")
        mockExternalQuery(mockServerClient, POST, "/register", "/jsonresponses/registerResponse.json")
        val body = """{"symbol": "SYMBOL", "faction": "CULT"}"""

        // when
        given()
            .contentType(ContentType.JSON)
            .body(body)
            .post("/api/register")
            .then()
            .statusCode(200)

        // then
        mockServerClient.verify(request("/register").withBody(json(body, MatchType.STRICT)), VerificationTimes.once())
    }
}
