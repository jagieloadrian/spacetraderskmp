package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.PATCH
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.POST
import com.anjo.spacetradersservice.generated.models.ExtractResourcesRequest
import com.anjo.spacetradersservice.generated.models.InstallMountRequest
import com.anjo.spacetradersservice.generated.models.JettisonRequest
import com.anjo.spacetradersservice.generated.models.JumpShipRequest
import com.anjo.spacetradersservice.generated.models.NavigateShipRequest
import com.anjo.spacetradersservice.generated.models.PatchShipNavRequest
import com.anjo.spacetradersservice.generated.models.PurchaseCargoRequest
import com.anjo.spacetradersservice.generated.models.PurchaseShipRequest
import com.anjo.spacetradersservice.generated.models.RefuelShipRequest
import com.anjo.spacetradersservice.generated.models.RemoveMountRequest
import com.anjo.spacetradersservice.generated.models.SellCargoRequest
import com.anjo.spacetradersservice.generated.models.ShipNavFlightMode
import com.anjo.spacetradersservice.generated.models.ShipRefineRequest
import com.anjo.spacetradersservice.generated.models.ShipType
import com.anjo.spacetradersservice.generated.models.Survey
import com.anjo.spacetradersservice.generated.models.SurveyDeposit
import com.anjo.spacetradersservice.generated.models.TradeSymbol
import com.anjo.spacetradersservice.testutils.Mapper
import com.anjo.spacetradersservice.testutils.field
import com.anjo.spacetradersservice.testutils.mockExternalError
import com.anjo.spacetradersservice.testutils.mockExternalQueryWithAuth
import com.anjo.spacetradersservice.testutils.readJson
import com.anjo.spacetradersservice.testutils.verifyMockServerRequest
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import java.time.Duration
import java.time.OffsetDateTime
import kotlin.test.Test

class FleetControllerTest : IntegrationTest() {
    @Test
    fun `should return the response when getMyShips is called`() {
        // given
        val token = testAgents.signIn()
        val path = "/my/ships"
        val jsonPath = "/jsonresponses/fleet/shipsResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/fleet")
            .then()
            .statusCode(200)
            .field("data") { it shouldNotBe null }
            .field("meta") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, "/my/ships", 1)
    }

    @Test
    fun `should return the response when getMyShip is called`() {
        // given
        val token = testAgents.signIn()
        val path = "/my/ships/string"
        val jsonPath = "/jsonresponses/fleet/shipResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/fleet/string")
            .then()
            .statusCode(200)
            .field("symbol") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, "/my/ships/string", 1)
    }

    @Test
    fun `should return the response when purchaseShip is called`() {
        // given
        val token = testAgents.signIn()
        val requestBody = PurchaseShipRequest(shipType = ShipType.SHIP_SURVEYOR, waypointSymbol = "Waypoint")
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        val path = "/my/ships"
        val jsonPath = "/jsonresponses/fleet/purchaseShipResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .post("/api/fleet")
            .then()
            .statusCode(200)
            .field("ship") { it shouldNotBe null }
            .field("agent") { it shouldNotBe null }
            .field("transaction") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships", 1, jsonRequestBody)
    }

    @Test
    fun `should return the response when orbitMyShip is called`() {
        // given
        val token = testAgents.signIn()
        val path = "/my/ships/string/orbit"
        val jsonPath = "/jsonresponses/fleet/shipNavResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .post("/api/fleet/string/orbit")
            .then()
            .statusCode(200)
            .field("systemSymbol") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/string/orbit", 1)
    }

    @Test
    fun `should return the response when refineOnShip is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val requestBody = ShipRefineRequest(ShipRefineRequest.Produce.FUEL)
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        val refinePath = "/my/ships/$shipId/refine"
        val refineJsonPath = "/jsonresponses/fleet/shipRefineResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, refinePath, refineJsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .post("/api/fleet/$shipId/refine-on-ship")
            .then()
            .statusCode(200)
            .field("cargo") { it shouldNotBe null }
            .field("cooldown") { it shouldNotBe null }
            .field("produced") { it shouldNotBe null }
            .field("consumed") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/refine", 1, jsonRequestBody)
    }

    @Test
    fun `should return the response when dockShip is called`() {
        // given
        val token = testAgents.signIn()
        val path = "/my/ships/string/dock"
        val jsonPath = "/jsonresponses/fleet/shipNavResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .post("/api/fleet/string/dock")
            .then()
            .statusCode(200)
            .field("waypointSymbol") { it shouldNotBe null }
            .field("systemSymbol") { it shouldNotBe null }
            .field("route") { it shouldNotBe null }
            .field("status") { it shouldNotBe null }
            .field("flightMode") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/string/dock", 1)
    }

    @Test
    fun `should return the response when createSurvey is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val surveyPath = "/my/ships/$shipId/survey"
        val surveyJsonPath = "/jsonresponses/fleet/surveyShipResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, surveyPath, surveyJsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .post("/api/fleet/$shipId/create-survey")
            .then()
            .statusCode(200)
            .field("cooldown") { it shouldNotBe null }
            .field("surveys") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/survey", 1)
    }

    @Test
    fun `should return the response when extractResource is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val extractPath = "/my/ships/$shipId/extract"
        val extractJsonPath = "/jsonresponses/fleet/extractShipResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, extractPath, extractJsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .post("/api/fleet/$shipId/extract-resource")
            .then()
            .statusCode(200)
            .field("cooldown") { it shouldNotBe null }
            .field("extraction") { it shouldNotBe null }
            .field("cargo") { it shouldNotBe null }
            .field("events") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/extract", 1)
    }

    @Test
    fun `should return the response when extractGas is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val siphonPath = "/my/ships/$shipId/siphon"
        val siphonJsonPath = "/jsonresponses/fleet/siphonShipResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, siphonPath, siphonJsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .post("/api/fleet/$shipId/extract-gas")
            .then()
            .statusCode(200)
            .field("cooldown") { it shouldNotBe null }
            .field("siphon") { it shouldNotBe null }
            .field("cargo") { it shouldNotBe null }
            .field("events") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/siphon", 1)
    }

    @Test
    fun `should return the response when extractFromWaypoint is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val survey =
            Survey(
                "signature",
                "symbol",
                listOf(SurveyDeposit("symbol")),
                OffsetDateTime.now(),
                Survey.PropertySize.LARGE,
            )
        val requestBody = ExtractResourcesRequest(survey)
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        val extractPath = "/my/ships/$shipId/extract/survey"
        val extractJsonPath = "/jsonresponses/fleet/extractShipResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, extractPath, extractJsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .post("/api/fleet/$shipId/extract-from-waypoint")
            .then()
            .statusCode(200)
            .field("cooldown") { it shouldNotBe null }
            .field("extraction") { it shouldNotBe null }
            .field("cargo") { it shouldNotBe null }
            .field("events") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/extract/survey", 1, """{"signature":"signature"}""")
    }

    @Test
    fun `should return the response when throwAwayResources is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val requestBody = JettisonRequest(TradeSymbol.FUEL, 1)
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        val path = "/my/ships/$shipId/jettison"
        val jsonPath = "/jsonresponses/fleet/shipCargoResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .post("/api/fleet/$shipId/jettison-resources")
            .then()
            .statusCode(200)
            .field("capacity") { it shouldNotBe null }
            .field("units") { it shouldNotBe null }
            .field("inventory") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/jettison", 1, jsonRequestBody)
    }

    @Test
    fun `should return the response when jumpByShip is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val requestBody = JumpShipRequest("waypoint")
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        val jumpPath = "/my/ships/$shipId/jump"
        val jumpJsonPath = "/jsonresponses/fleet/jumpShipResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, jumpPath, jumpJsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .post("/api/fleet/$shipId/jump")
            .then()
            .statusCode(200)
            .field("nav") { it shouldNotBe null }
            .field("cooldown") { it shouldNotBe null }
            .field("transaction") { it shouldNotBe null }
            .field("agent") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/jump", 1, jsonRequestBody)
    }

    @Test
    fun `should return the response when navigate is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val requestBody = NavigateShipRequest("waypoint")
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        val navigatePath = "/my/ships/$shipId/navigate"
        val navigateJsonPath = "/jsonresponses/fleet/navShipResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, navigatePath, navigateJsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .post("/api/fleet/$shipId/navigate")
            .then()
            .statusCode(200)
            .field("nav") { it shouldNotBe null }
            .field("fuel") { it shouldNotBe null }
            .field("events") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/navigate", 1, jsonRequestBody)
    }

    @Test
    fun `should return the response when changeFlightMode is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val requestBody = PatchShipNavRequest(ShipNavFlightMode.STEALTH)
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        val path = "/my/ships/$shipId/nav"
        val jsonPath = "/jsonresponses/fleet/patchShipNavResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, PATCH, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .`when`()
            .patch("/api/fleet/$shipId/flight-mode")
            .then()
            .statusCode(200)
            .field("nav.flightMode") { it shouldBe "STEALTH" }
            .field("fuel.current") { it shouldBe 90 }
            .field("events.size()") { it shouldBe 0 }

        // then
        mockServerClient.verifyMockServerRequest(PATCH.name, "/my/ships/$shipId/nav", 1, jsonRequestBody)
    }

    @Test
    fun `should return the response when warpShip is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val requestBody = NavigateShipRequest("waypoint")
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        val warpPath = "/my/ships/$shipId/warp"
        val warpJsonPath = "/jsonresponses/fleet/warpShipResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, warpPath, warpJsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .post("/api/fleet/$shipId/warp")
            .then()
            .statusCode(200)
            .field("nav") { it shouldNotBe null }
            .field("fuel") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/warp", 1, jsonRequestBody)
    }

    @Test
    fun `should return the response when sellCargo is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val requestBody = SellCargoRequest(TradeSymbol.FUEL, 1)
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        val sellPath = "/my/ships/$shipId/sell"
        val sellJsonPath = "/jsonresponses/fleet/sellShipResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, sellPath, sellJsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .post("/api/fleet/$shipId/sell-cargo")
            .then()
            .statusCode(200)
            .field("agent") { it shouldNotBe null }
            .field("cargo") { it shouldNotBe null }
            .field("transaction") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/sell", 1, jsonRequestBody)
    }

    @Test
    fun `should return the response when refuelShip is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val requestBody = RefuelShipRequest(2, true)
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        val path = "/my/ships/$shipId/refuel"
        val jsonPath = "/jsonresponses/fleet/refuelShipResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .post("/api/fleet/$shipId/refuel-ship")
            .then()
            .statusCode(200)
            .field("agent") { it shouldNotBe null }
            .field("fuel") { it shouldNotBe null }
            .field("transaction") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/refuel", 1, jsonRequestBody)
    }

    @Test
    fun `should return the response when purchaseCargo is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val requestBody = PurchaseCargoRequest(TradeSymbol.FOOD, 2)
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        val path = "/my/ships/$shipId/purchase"
        val jsonPath = "/jsonresponses/fleet/purchaseCargoResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .post("/api/fleet/$shipId/purchase-cargo")
            .then()
            .statusCode(200)
            .field("agent") { it shouldNotBe null }
            .field("cargo") { it shouldNotBe null }
            .field("transaction") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/purchase", 1, jsonRequestBody)
    }

    @Test
    fun `should return the response when negotiateContract is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val path = "/my/ships/$shipId/negotiate/contract"
        val jsonPath = "/jsonresponses/contract/negotiateContractResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .post("/api/fleet/$shipId/negotiate-contract")
            .then()
            .statusCode(200)
            .field("id") { it shouldNotBe null }
            .field("factionSymbol") { it shouldNotBe null }
            .field("type") { it shouldNotBe null }
            .field("terms") { it shouldNotBe null }
            .field("accepted") { it shouldNotBe null }
            .field("fulfilled") { it shouldNotBe null }
            .field("expiration") { it shouldNotBe null }
            .field("deadlineToAccept") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/negotiate/contract", 1)
    }

    @Test
    fun `should return the response when installMount is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val requestBody = InstallMountRequest("FUEL")
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        val path = "/my/ships/$shipId/mounts/install"
        val jsonPath = "/jsonresponses/fleet/installMountResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .post("/api/fleet/$shipId/mount")
            .then()
            .statusCode(200)
            .field("agent") { it shouldNotBe null }
            .field("mounts") { it shouldNotBe null }
            .field("cargo") { it shouldNotBe null }
            .field("transaction") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/mounts/install", 1, jsonRequestBody)
    }

    @Test
    fun `should return the response when removeMount is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val requestBody = RemoveMountRequest("FUEL")
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        val path = "/my/ships/$shipId/mounts/remove"
        val jsonPath = "/jsonresponses/fleet/installMountResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .delete("/api/fleet/$shipId/mount")
            .then()
            .statusCode(200)
            .field("agent") { it shouldNotBe null }
            .field("mounts") { it shouldNotBe null }
            .field("cargo") { it shouldNotBe null }
            .field("transaction") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/mounts/remove", 1, jsonRequestBody)
    }

    @Test
    fun `should return the response when getPossibleValueFromScrapShip is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val path = "/my/ships/$shipId/scrap"
        val jsonPath = "/jsonresponses/fleet/scrapTransactionResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/fleet/$shipId/scrap")
            .then()
            .statusCode(200)
            .field("waypointSymbol") { it shouldNotBe null }
            .field("shipSymbol") { it shouldNotBe null }
            .field("totalPrice") { it shouldNotBe null }
            .field("timestamp") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, "/my/ships/$shipId/scrap", 1)
    }

    @Test
    fun `should return the response when scrapShip is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val path = "/my/ships/$shipId/scrap"
        val jsonPath = "/jsonresponses/fleet/scrapShipResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .post("/api/fleet/$shipId/scrap")
            .then()
            .statusCode(200)
            .field("agent") { it shouldNotBe null }
            .field("transaction") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/scrap", 1)
    }

    @Test
    fun `should return the response when getCostOfRepair is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val path = "/my/ships/$shipId/repair"
        val jsonPath = "/jsonresponses/fleet/scrapTransactionResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/fleet/$shipId/repair")
            .then()
            .statusCode(200)
            .field("waypointSymbol") { it shouldNotBe null }
            .field("shipSymbol") { it shouldNotBe null }
            .field("totalPrice") { it shouldNotBe null }
            .field("timestamp") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, "/my/ships/$shipId/repair", 1)
    }

    @Test
    fun `should return the response when repairShip is called`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        val path = "/my/ships/$shipId/repair"
        val jsonPath = "/jsonresponses/fleet/repairShipResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .post("/api/fleet/$shipId/repair")
            .then()
            .statusCode(200)
            .field("agent") { it shouldNotBe null }
            .field("transaction") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/repair", 1)
    }

    @Test
    fun `should return 400 when extractFromWaypoint has no survey`() {
        // given
        val errorMessage = "This endpoint required properly request body"
        val shipId = "shipId"
        val token = testAgents.signIn()
        val requestBody = ExtractResourcesRequest(null)
        val jsonRequestBody = Mapper.writeAsString(requestBody)
        // when & then
        given()
            .contentType(ContentType.JSON)
            .body(jsonRequestBody)
            .post("/api/fleet/$shipId/extract-from-waypoint")
            .then()
            .statusCode(400)
            .field("message") { it shouldBe errorMessage }
    }

    @Test
    fun `should install module when it is in the cargo`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        mockExternalQueryWithAuth(
            mockServerClient,
            token,
            POST,
            "/my/ships/$shipId/modules/install",
            "/jsonresponses/fleet/installModuleResponse.json",
        )

        // when
        given()
            .contentType(ContentType.JSON)
            .body("""{"symbol": "MODULE_CARGO_HOLD_I"}""")
            .post("/api/fleet/$shipId/module")
            .then()
            .statusCode(200)
            .field("agent") { it shouldNotBe null }
            .field("modules.size()") { it shouldBe 1 }
            .field("cargo") { it shouldNotBe null }
            .field("transaction") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/modules/install", 1)
    }

    @Test
    fun `should remove module when it is installed`() {
        // given
        val shipId = "shipId"
        val token = testAgents.signIn()
        mockExternalQueryWithAuth(
            mockServerClient,
            token,
            POST,
            "/my/ships/$shipId/modules/remove",
            "/jsonresponses/fleet/installModuleResponse.json",
        )

        // when
        given()
            .contentType(ContentType.JSON)
            .body("""{"symbol": "MODULE_WARP_DRIVE_I"}""")
            .delete("/api/fleet/$shipId/module")
            .then()
            .statusCode(200)
            .field("agent") { it shouldNotBe null }
            .field("modules.size()") { it shouldBe 1 }
            .field("cargo") { it shouldNotBe null }
            .field("transaction") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/ships/$shipId/modules/remove", 1)
    }

    @Test
    fun `should return the message of the game when it rejects the action`() {
        // given
        testAgents.signIn()
        val shipId = "shipId"
        mockExternalError(mockServerClient, GET, "/my/ships/$shipId", 422, readJson("/jsonresponses/gameErrorResponse.json"))

        // when & then
        given()
            .get("/api/fleet/$shipId")
            .then()
            .statusCode(422)
            .field("message") { it shouldBe "Ship module slots exceeded." }
    }

    @Test
    fun `should keep the status when the game error has no JSON body`() {
        // given
        testAgents.signIn()
        val shipId = "shipId"
        mockExternalError(mockServerClient, GET, "/my/ships/$shipId", 502, "<html>Bad Gateway</html>")

        // when & then
        given()
            .get("/api/fleet/$shipId")
            .then()
            .statusCode(502)
            .field("message") { it shouldNotBe null }
    }

    @Test
    fun `should return 404 when the user has no agent`() {
        // given
        testAgents.signInWithoutAgent()

        // when & then
        given()
            .get("/api/fleet")
            .then()
            .statusCode(404)
            .field("message") { it shouldBe "You have no agent in the current server reset" }
        mockServerClient.verifyMockServerRequest(GET.name, "/my/ships", 0)
    }

    @Test
    fun `should return 404 when the agent belongs to a previous reset`() {
        // given
        testAgents.signIn(resetIn = Duration.ofSeconds(-1))

        // when & then
        given()
            .get("/api/fleet")
            .then()
            .statusCode(404)
        mockServerClient.verifyMockServerRequest(GET.name, "/my/ships", 0)
    }

    @Test
    fun `should return 502 when the game rejects the agent token`() {
        // given
        testAgents.signIn()
        mockExternalError(mockServerClient, GET, "/my/ships", 401, """{"error": {"message": "Token expired", "code": 4100}}""")

        // when & then
        given()
            .get("/api/fleet")
            .then()
            .statusCode(502)
            .field("message") { it shouldBe "Token expired" }
    }
}
