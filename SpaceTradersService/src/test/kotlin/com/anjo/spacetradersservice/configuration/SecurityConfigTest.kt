package com.anjo.spacetradersservice.configuration

import com.anjo.spacetradersservice.TestcontainersConfiguration
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.testutils.TestMockServer
import com.anjo.spacetradersservice.testutils.mockExternalQuery
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import io.restassured.RestAssured
import io.restassured.RestAssured.given
import org.hamcrest.CoreMatchers.`is`
import org.hamcrest.CoreMatchers.nullValue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.Arguments.arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockserver.client.MockServerClient
import org.mockserver.model.HttpRequest.request
import org.mockserver.model.HttpResponse.response
import org.mockserver.model.MediaType
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.time.Instant
import java.util.Date
import kotlin.test.Test

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration::class)
class SecurityConfigTest {
    @LocalServerPort
    val port: Int = 0

    @BeforeEach
    fun setUp() {
        RestAssured.port = port
        RestAssured.authentication = RestAssured.DEFAULT_AUTH
        val mockServerClient = TestMockServer.client
        mockServerClient.reset()
        mockServerClient.respondWith(
            "/.well-known/openid-configuration",
            """{"issuer": "$issuer", "jwks_uri": "$issuer/jwks", "subject_types_supported": ["public"]}""",
        )
        mockServerClient.respondWith("/jwks", JWKSet(signingKey.toPublicJWK()).toString())
        mockExternalQuery(mockServerClient, GET, "/", "/jsonresponses/statusResponse.json")
    }

    @Test
    fun `should return data when the token is valid and has the role`() {
        // when & then
        given()
            .auth()
            .oauth2(token())
            .get("/api/status")
            .then()
            .statusCode(200)
    }

    @ParameterizedTest
    @MethodSource("invalidTokens")
    fun `should return 401 when the token is invalid`(
        name: String,
        token: String,
    ) {
        // when & then
        given()
            .auth()
            .oauth2(token)
            .get("/api/status")
            .then()
            .statusCode(401)
            .body("errorMessage", `is`("Sign in is required"))
    }

    @ParameterizedTest
    @ValueSource(strings = ["/api/status", "/api/fleet", "/api/register", "/api/auth/email", "/actuator/env"])
    fun `should return 401 when there is no token`(path: String) {
        // when & then
        given()
            .get(path)
            .then()
            .statusCode(401)
            .body("httpStatusCode", `is`(401))
    }

    @Test
    fun `should return 403 when the token has no role`() {
        // when & then
        given()
            .auth()
            .oauth2(token(groups = listOf("family")))
            .get("/api/status")
            .then()
            .statusCode(403)
            .body("errorMessage", `is`("Role spacetraders-user is required"))
    }

    @Test
    fun `should accept the preflight request when the origin is allowed`() {
        // when & then
        preflight("http://ui.example.com").statusCode(200).header("Access-Control-Allow-Origin", "http://ui.example.com")
    }

    @Test
    fun `should reject the preflight request when the origin is unknown`() {
        // when & then
        preflight("http://evil.example.com").statusCode(403).header("Access-Control-Allow-Origin", nullValue())
    }

    @ParameterizedTest
    @ValueSource(strings = ["/actuator/health", "/v3/api-docs"])
    fun `should be public when the path holds no user data`(path: String) {
        // when & then
        given().get(path).then().statusCode(200)
    }

    private fun preflight(origin: String) =
        given()
            .header("Origin", origin)
            .header("Access-Control-Request-Method", "GET")
            .header("Access-Control-Request-Headers", "authorization")
            .options("/api/status")
            .then()

    private fun MockServerClient.respondWith(
        path: String,
        body: String,
    ) {
        `when`(request().withPath(path)).respond(response().withContentType(MediaType.APPLICATION_JSON).withBody(body))
    }

    companion object {
        private val signingKey = RSAKeyGenerator(2048).keyID("test").generate()
        private val otherKey = RSAKeyGenerator(2048).keyID("test").generate()

        private val issuer = TestMockServer.endpoint

        @JvmStatic
        @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            registry.add("app.baseUrl") { issuer }
            registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri") { issuer }
        }

        @JvmStatic
        fun invalidTokens(): List<Arguments> =
            listOf(
                arguments("wrong audience", token(audience = "other-app")),
                arguments("wrong issuer", token(issuer = "http://evil.example.com")),
                arguments("expired", token(expiresAt = Instant.now().minusSeconds(3600))),
                arguments("wrong signature", token(key = otherKey)),
                arguments("not a token", "invalid"),
            )

        private fun token(
            audience: String = "spacetraders",
            issuer: String = this.issuer,
            expiresAt: Instant = Instant.now().plusSeconds(3600),
            groups: List<String> = listOf("spacetraders-user"),
            key: RSAKey = signingKey,
        ): String {
            val claims =
                JWTClaimsSet
                    .Builder()
                    .subject("sub")
                    .audience(audience)
                    .issuer(issuer)
                    .expirationTime(Date.from(expiresAt))
                    .claim("groups", groups)
                    .build()
            val header = JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.keyID).build()
            return SignedJWT(header, claims).apply { sign(RSASSASigner(key)) }.serialize()
        }
    }
}
