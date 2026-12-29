package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.TestSignInConfiguration
import com.anjo.spacetradersservice.TestcontainersConfiguration
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.POST
import com.anjo.spacetradersservice.generated.models.FactionSymbol
import com.anjo.spacetradersservice.generated.models.RegisterRequest
import com.anjo.spacetradersservice.repository.RegisteredAgentRepository
import com.anjo.spacetradersservice.service.TokenCipher
import com.anjo.spacetradersservice.testutils.Mapper
import com.anjo.spacetradersservice.testutils.TestAgents
import com.anjo.spacetradersservice.testutils.mockExternalQuery
import com.anjo.spacetradersservice.testutils.mockExternalQueryWithAuth
import com.anjo.spacetradersservice.testutils.verifyMockServerRequest
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.restassured.RestAssured
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import java.time.Instant
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.`is`
import org.hamcrest.CoreMatchers.nullValue
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.mockserver.client.MockServerClient
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.containers.MockServerContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.utility.DockerImageName

@Testcontainers
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration::class, TestSignInConfiguration::class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RegisterControllerTest {
    @LocalServerPort
    val port: Int = 0
    private lateinit var mockServerClient: MockServerClient
    @Autowired
    private lateinit var testAgents: TestAgents
    @Autowired
    private lateinit var registeredAgentRepository: RegisteredAgentRepository
    @Autowired
    private lateinit var tokenCipher: TokenCipher

    companion object {
        @Container
        val mockServerContainer = MockServerContainer(DockerImageName.parse("mockserver/mockserver:5.15.0"))

        @JvmStatic
        @DynamicPropertySource
        fun dataSourceProperties(registry: DynamicPropertyRegistry) {
            registry.add("app.baseUrl") { mockServerContainer.endpoint }
        }
    }

    @BeforeEach
    fun setUp() {
        RestAssured.port = port
        testAgents.signInWithoutAgent()
        mockServerClient = MockServerClient(mockServerContainer.host, mockServerContainer.serverPort)
    }

    @AfterEach
    fun tearDown() {
        mockServerClient.reset()
        registeredAgentRepository.deleteAll()
    }

    @Test
    fun `given mockResponse when call api register then return AgentResponse`(): Unit = runTest {
        //given
        val path = "/register"
        val requestBody = RegisterRequest(faction = FactionSymbol.CULT, "symbol", "email@example.com")
        val jsonRequestBody = Mapper.writeAsString(requestBody)

        mockExternalQuery(mockServerClient, GET, "/", "/jsonresponses/statusResponse.json")
        mockExternalQueryWithAuth(
                mockServerClient, "account-token", POST, path, "/jsonresponses/registerResponse.json")

        //when
        given()
                .contentType(ContentType.JSON)
                .body(jsonRequestBody)
                .post("/api/register")
                .then()
                .statusCode(200)
                .body("agent.symbol", `is`("string"))
                .body("ships.size()", `is`(1))
                .body("token", nullValue())

        //then
        mockServerClient.verifyMockServerRequest(POST.name, path, 1)
        val saved = registeredAgentRepository.findAll().single()
        saved.resetDate shouldBe Instant.parse("2999-01-02T15:00:00Z")
        saved.encryptedToken shouldNotContain "string"
        tokenCipher.decrypt(saved.encryptedToken) shouldBe "string"
    }

    @Test
    fun `given bad resetDate when call api register then return 400`() {
        //given
        val path = "/register"
        val requestBody = RegisterRequest(faction = FactionSymbol.CULT, "symbol", "email@example.com")
        val jsonRequestBody = Mapper.writeAsString(requestBody)

        mockExternalQuery(mockServerClient, GET, "/", "/jsonresponses/pastResetStatusResponse.json")

        //when
        given()
                .contentType(ContentType.JSON)
                .body(jsonRequestBody)
                .post("/api/register")
                .then()
                .statusCode(400)
                .body("errorMessage", `is`("Non valid resetDate"))

        //then

        mockServerClient.verifyMockServerRequest(POST.name, path, 0)
        registeredAgentRepository.findAll() shouldHaveSize 0
    }

    @Test
    fun `should return 409 when the user already has an agent`() {
        // given
        testAgents.signIn()

        // when & then
        given()
                .contentType(ContentType.JSON)
                .body("""{"symbol": "SYMBOL", "faction": "CULT"}""")
                .post("/api/register")
                .then()
                .statusCode(409)
        mockServerClient.verifyMockServerRequest(POST.name, "/register", 0)
    }
}
