package com.anjo.spacetradersservice

import com.anjo.spacetradersservice.configuration.AppProperties
import com.anjo.spacetradersservice.service.TokenCipher
import com.anjo.spacetradersservice.testutils.field
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.restassured.RestAssured
import io.restassured.RestAssured.get
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.getPosixFilePermissions
import kotlin.io.path.writeText

@ActiveProfiles("test", "local")
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["local.user.sub=local-user", "local.user.groups=spacetraders-user", "app.accountToken="],
)
@Import(TestcontainersConfiguration::class)
class LocalModeTest {
    @LocalServerPort
    private var port: Int = 0

    @BeforeEach
    fun setUp() {
        RestAssured.port = port
    }

    @Test
    fun `should accept the account token without a sign-in when the request comes from the local page`() {
        // given
        get("/api/account-token")
            .then()
            .statusCode(200)
            .field("configured") { it shouldBe false }
            .field("editable") { it shouldBe true }

        // when
        putToken("http://localhost:$port").then().statusCode(204)

        // then
        val state = get("/api/account-token")
        state.then().field("configured") { it shouldBe true }
        state.asString() shouldNotContain "new.token"
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "two words", "line\\nbreak"])
    fun `should refuse the token when it has other characters than a token`(token: String) {
        // when & then
        given()
            .contentType(ContentType.JSON)
            .body("""{"token":"$token"}""")
            .put("/api/account-token")
            .then()
            .statusCode(400)
            .field("details") { it shouldBe listOf("token must be an account token") }
    }

    @Test
    fun `should refuse a change when another website sends it`() {
        // when & then
        putToken("https://evil.example.com").then().statusCode(403)
    }

    @ParameterizedTest
    @ValueSource(strings = ["/api/agents/me", "/"])
    fun `should refuse the request when a foreign name points at this computer`(path: String) {
        // when & then
        given()
            .header("Host", "evil.example.com:$port")
            .get(path)
            .then()
            .statusCode(403)
            .field("message") { it shouldBe "The game answers only on this computer" }
    }

    @Test
    fun `should look for the web page without a sign-in when it is opened`() {
        // when & then
        get("/missing.js").then().statusCode(404)
    }

    @Test
    fun `should create the token key once when the application starts`() {
        // given
        val file = directory.resolve("key")

        // when
        val key = tokenKey(file)

        // then
        tokenKey(file) shouldBe key
        file.getPosixFilePermissions().let(PosixFilePermissions::toString) shouldBe "rw-------"
        val cipher = TokenCipher(AppProperties(baseUrl = "", tokenKey = key))
        cipher.decrypt(cipher.encrypt("token")) shouldBe "token"
    }

    @Test
    fun `should create the token key again when the file is empty`() {
        // given
        val file = directory.resolve("empty-key").apply { writeText("\n") }

        // when
        val key = tokenKey(file)

        // then
        key.isBlank() shouldBe false
        file.writeText("$key\n")
        tokenKey(file) shouldBe key
    }

    private fun putToken(origin: String) =
        given()
            .header("Origin", origin)
            .contentType(ContentType.JSON)
            .body("""{"token":" new.token "}""")
            .put("/api/account-token")

    companion object {
        @TempDir
        @JvmStatic
        lateinit var directory: Path

        @JvmStatic
        @DynamicPropertySource
        fun files(registry: DynamicPropertyRegistry) {
            registry.add("app.accountTokenFile") { directory.resolve("account-token") }
        }
    }
}
