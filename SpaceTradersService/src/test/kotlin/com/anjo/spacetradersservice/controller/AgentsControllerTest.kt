package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.testutils.mockExternalError
import com.anjo.spacetradersservice.testutils.mockExternalQuery
import com.anjo.spacetradersservice.testutils.mockExternalQueryWithAuth
import com.anjo.spacetradersservice.testutils.verifyMockServerRequest
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import org.hamcrest.CoreMatchers.`is`
import org.hamcrest.CoreMatchers.notNullValue
import kotlin.test.Test

class AgentsControllerTest : IntegrationTest() {
    @Test
    fun `given mockAgent when ask about specific agent then return response`() {
        // given
        val path = "/agents/string"
        val jsonPath = "/jsonresponses/agentResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/agents/{agentId}", "string")
            .then()
            .statusCode(200)
            .body("symbol", `is`("string"))

        // then
        mockServerClient.verifyMockServerRequest(GET.name, "/agents/string", 1)
    }

    @Test
    fun `given mockAgent when ask about myAgent then return response`() {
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
            .body("symbol", `is`("string"))

        // then
        mockServerClient.verifyMockServerRequest(GET.name, "/my/agent", 1)
    }

    @Test
    fun `given mockAgents when ask about agents then return response`() {
        // given
        val path = "/agents"
        val jsonPath = "/jsonresponses/agentsResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/agents")
            .then()
            .statusCode(200)
            .body("data", notNullValue())
            .body("meta", notNullValue())

        // then
        mockServerClient.verifyMockServerRequest(GET.name, "/agents", 1)
    }

    @Test
    fun `given mockAgents when ask about agents then return 404`() {
        // given
        mockExternalError(mockServerClient, GET, "/agents", 404, "")

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/agents")
            .then()
            .statusCode(404)
            .body("errorMessage", notNullValue())

        // then
        mockServerClient.verifyMockServerRequest(GET.name, "/agents", 1)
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
