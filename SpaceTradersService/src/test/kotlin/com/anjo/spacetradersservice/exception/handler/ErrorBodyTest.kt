package com.anjo.spacetradersservice.exception.handler

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.testutils.field
import io.kotest.matchers.shouldBe
import io.restassured.RestAssured.get
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import io.restassured.response.Response
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class ErrorBodyTest : IntegrationTest() {
    @Test
    fun `should answer with the error body when the address is unknown`() {
        // when & then
        get("/api/nothing").shouldRefuse(404, "Not Found", "This address does not exist")
    }

    @Test
    fun `should answer with the error body when the method is not supported`() {
        // when & then
        given().delete("/api/status").shouldRefuse(405, "Method Not Allowed", "The request is not supported")
    }

    @ParameterizedTest
    @ValueSource(strings = ["/api/solar-system?page=first", "/api/solar-system/X1-T/waypoints?type=CASTLE"])
    fun `should answer with the error body when a parameter is wrong`(path: String) {
        // when & then
        get(path).shouldRefuse(400, "Bad Request", "The request is not valid")
    }

    @ParameterizedTest
    @ValueSource(strings = ["{", """{"symbol":"NAME"}""", """{"symbol":"NAME","faction":"NOBODY"}"""])
    fun `should answer with the error body when the request cannot be read`(body: String) {
        // when & then
        register(body).shouldRefuse(400, "Bad Request", "The request is not valid")
    }

    @Test
    fun `should name the wrong fields when the request is not valid`() {
        // when
        val response = register("""{"symbol":"AB","faction":"CULT","email":"nobody"}""")

        // then
        response.then().field("details") {
            (it as List<*>).toSet() shouldBe
                setOf("symbol size must be between 3 and 14", "email must be a well-formed email address")
        }
    }

    private fun register(body: String): Response = given().contentType(ContentType.JSON).body(body).post("/api/register")

    private fun Response.shouldRefuse(
        status: Int,
        error: String,
        message: String,
    ) {
        then()
            .statusCode(status)
            .field("error") { it shouldBe error }
            .field("message") { it shouldBe message }
            .field("details") { it shouldBe emptyList<String>() }
    }
}
