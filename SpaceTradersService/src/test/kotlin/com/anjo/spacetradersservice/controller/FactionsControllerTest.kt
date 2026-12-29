package com.anjo.spacetradersservice.controller

import org.hamcrest.CoreMatchers.`is`
import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.testutils.mockExternalQuery
import com.anjo.spacetradersservice.testutils.mockExternalQueryWithAuth
import com.anjo.spacetradersservice.testutils.verifyMockServerRequest
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import kotlin.test.Test
import org.hamcrest.CoreMatchers.notNullValue

class FactionsControllerTest : IntegrationTest() {

    @Test
    fun `given mock response when getAllFactions then return response`() {
        //given
        val path = "/factions"
        val jsnoPath = "/jsonresponses/factionsResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsnoPath)

        //when
        given()
                .contentType(ContentType.JSON)
                .get("/api/factions")
                .then()
                .statusCode(200)
                .body("data", notNullValue())
                .body("meta", notNullValue())

        //then
        mockServerClient.verifyMockServerRequest(GET.name, "/factions", 1)
    }

    @Test
    fun `given mock response when getFactions then return response`() {
        //given
        val token = testAgents.signIn()
        val path = "/factions/string"
        val jsonPath = "/jsonresponses/factionResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, GET, path, jsonPath)

        //when
        given()
                .contentType(ContentType.JSON)
                .get("/api/factions/string")
                .then()
                .statusCode(200)
                .body("name", `is`("string"))

        //then
        mockServerClient.verifyMockServerRequest(GET.name, "/factions/string", 1)
    }
}