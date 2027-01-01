package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.POST
import com.anjo.spacetradersservice.generated.models.SupplyConstructionRequest
import com.anjo.spacetradersservice.generated.models.WaypointType
import com.anjo.spacetradersservice.testutils.field
import com.anjo.spacetradersservice.testutils.mockExternalQuery
import com.anjo.spacetradersservice.testutils.mockExternalQueryWithAuth
import com.anjo.spacetradersservice.testutils.verifyMockServerRequest
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockserver.model.HttpRequest.request
import org.mockserver.verify.VerificationTimes
import kotlin.test.Test

class SystemControllerTest : IntegrationTest() {
    @Test
    fun `should return the response when getAllSystems is called`() {
        // given
        val path = "/systems"
        val jsonPath = "/jsonresponses/system/systemsResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/solar-system")
            .then()
            .statusCode(200)
            .field("data") { it shouldNotBe null }
            .field("meta") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, "/systems", 1)
    }

    @Test
    fun `should return the response when getSystem is called`() {
        // given
        val path = "/systems/string"
        val jsonPath = "/jsonresponses/system/systemResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/solar-system/string")
            .then()
            .statusCode(200)
            .field("symbol") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, path, 1)
    }

    @Test
    fun `should list full pages of shipyards when only a trait is given`() {
        // given
        val path = "/systems/string/waypoints"
        mockExternalQuery(mockServerClient, GET, path, "/jsonresponses/system/systemWaypointsResponse.json")

        // when
        given()
            .queryParam("traits", "SHIPYARD")
            .get("/api/solar-system/string/waypoints")
            .then()
            .statusCode(200)

        // then
        mockServerClient.verify(
            request(path).withQueryStringParameter("traits", "SHIPYARD").withQueryStringParameter("limit", "20"),
            VerificationTimes.once(),
        )
    }

    @Test
    fun `should leave out the traits when no trait is given`() {
        // given
        val path = "/systems/string/waypoints"
        mockExternalQuery(mockServerClient, GET, path, "/jsonresponses/system/systemWaypointsResponse.json")

        // when
        given().get("/api/solar-system/string/waypoints").then().statusCode(200)

        // then
        mockServerClient.verify(request(path), VerificationTimes.once())
        mockServerClient.verify(request(path).withQueryStringParameter("traits", ".*"), VerificationTimes.exactly(0))
    }

    @Test
    fun `should return the response when getSystemWaypoints is called`() {
        // given
        val path = "/systems/string/waypoints"
        val jsonPath = "/jsonresponses/system/systemWaypointsResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .queryParam("type", WaypointType.PLANET)
            .get("/api/solar-system/string/waypoints")
            .then()
            .statusCode(200)
            .field("data") { it shouldNotBe null }
            .field("meta") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, path, 1)
    }

    @Test
    fun `should return the response when getSystemWaypoint is called`() {
        // given
        val path = "/systems/string/waypoints/waypoint"
        val jsonPath = "/jsonresponses/system/systemWaypointResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/solar-system/string/waypoints/waypoint")
            .then()
            .statusCode(200)
            .field("symbol") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, path, 1)
    }

    @Test
    fun `should return the response when getMarket is called`() {
        // given
        val path = "/systems/string/waypoints/waypoint/market"
        val jsonPath = "/jsonresponses/system/systemMarketResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/solar-system/string/waypoints/waypoint/market")
            .then()
            .statusCode(200)
            .field("symbol") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, path, 1)
    }

    @Test
    fun `should return the response when getShipyard is called`() {
        // given
        val path = "/systems/string/waypoints/waypoint/shipyard"
        val jsonPath = "/jsonresponses/system/systemShipyardResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/solar-system/string/waypoints/waypoint/shipyard")
            .then()
            .statusCode(200)
            .field("symbol") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, path, 1)
    }

    @Test
    fun `should return the response when getJumpGate is called`() {
        // given
        val path = "/systems/string/waypoints/waypoint/jump-gate"
        val jsonPath = "/jsonresponses/system/systemJumpResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/solar-system/string/waypoints/waypoint/jump-gate")
            .then()
            .statusCode(200)
            .field("symbol") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, path, 1)
    }

    @Test
    fun `should return the response when getConstruction is called`() {
        // given
        val path = "/systems/string/waypoints/waypoint/construction"
        val jsonPath = "/jsonresponses/system/systemConstructionResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/solar-system/string/waypoints/waypoint/construction")
            .then()
            .statusCode(200)
            .field("symbol") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, path, 1)
    }

    @Test
    fun `should return the response when supplyConstruction is called`() {
        // given
        val path = "/systems/string/waypoints/waypoint"
        val token = testAgents.signIn()
        val body = SupplyConstructionRequest("string", "trade", 1)
        val jsonPath = "/jsonresponses/system/systemWaypointResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsonPath)
        val supplyPath = "/systems/string/waypoints/waypoint/construction/supply"
        val supplyJsonPath = "/jsonresponses/system/systemSupplyConstructionResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, supplyPath, supplyJsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(body)
            .post("/api/solar-system/string/waypoints/waypoint/construction")
            .then()
            .statusCode(200)
            .field("construction") { it shouldNotBe null }
            .field("cargo") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, supplyPath, 1)
        mockServerClient.verifyMockServerRequest(GET.name, path, 1)
    }

    @Test
    fun `should return the error when supplyConstruction is called for a finished place`() {
        // given
        val errorMessage = "Waypoint is not under construction"
        val path = "/systems/string/waypoints/waypoint"
        val token = testAgents.signIn()
        val body = SupplyConstructionRequest("string", "trade", 1)
        val jsonPath = "/jsonresponses/system/systemWaypointNotUnderConstResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(body)
            .post("/api/solar-system/string/waypoints/waypoint/construction")
            .then()
            .statusCode(400)
            .field("message") { it shouldBe errorMessage }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, path, 1)
    }

    @ParameterizedTest
    @CsvSource("market, systemMarketResponse", "shipyard, systemShipyardResponse")
    fun `should send the agent token when prices are requested`(
        resource: String,
        response: String,
    ) {
        // given
        val token = testAgents.signIn()
        val path = "/systems/string/waypoints/waypoint/$resource"
        mockExternalQueryWithAuth(mockServerClient, token, GET, path, "/jsonresponses/system/$response.json")

        // then
        given().get("/api/solar-system/string/waypoints/waypoint/$resource").then().statusCode(200)
    }
}
