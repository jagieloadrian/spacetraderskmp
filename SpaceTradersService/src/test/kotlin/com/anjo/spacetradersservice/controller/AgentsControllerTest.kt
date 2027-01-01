package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.testutils.field
import com.anjo.spacetradersservice.testutils.mockExternalError
import com.anjo.spacetradersservice.testutils.mockExternalQuery
import com.anjo.spacetradersservice.testutils.mockExternalQueryWithAuth
import com.anjo.spacetradersservice.testutils.verifyMockServerRequest
import io.kotest.matchers.shouldBe
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import kotlin.test.Test

class AgentsControllerTest : IntegrationTest() {
    @Test
    fun `should return the own agent when the user is signed in`() {
        // given
        val token = testAgents.signIn()
        val path = "/my/agent"
        val jsonPath = "/jsonresponses/agentResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/agents/me")
            .then()
            .statusCode(200)
            .field("symbol") { it shouldBe "string" }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, "/my/agent", 1)
    }

    @Test
    fun `should report no agent when the server was reset earlier than announced`() {
        // given
        testAgents.signIn()
        mockExternalError(mockServerClient, GET, "/my/agent", 401, """{"error":{"code":4113,"message":"Old token"}}""")
        mockExternalQuery(mockServerClient, GET, "/", "/jsonresponses/statusResponse.json")

        // when & then
        given().get("/api/agents/me").then().statusCode(404)
    }
}
