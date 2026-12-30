package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.POST
import com.anjo.spacetradersservice.generated.models.DeliverContractRequest
import com.anjo.spacetradersservice.generated.models.TradeSymbol
import com.anjo.spacetradersservice.testutils.mockExternalQueryWithAuth
import com.anjo.spacetradersservice.testutils.verifyMockServerRequest
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import org.hamcrest.CoreMatchers.`is`
import org.hamcrest.CoreMatchers.notNullValue
import java.util.UUID
import kotlin.test.Test

class ContractsControllerTest : IntegrationTest() {
    @Test
    fun `given auth token when getMyContracts then return response`() {
        // given
        val token = testAgents.signIn()
        val path = "/my/contracts"
        val jsonPath = "/jsonresponses/contract/contractsResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/contracts")
            .then()
            .statusCode(200)
            .body("data", notNullValue())
            .body("meta", notNullValue())

        // then
        mockServerClient.verifyMockServerRequest(GET.name, "/my/contracts", 1)
    }

    @Test
    fun `given auth token when getMyContract then return response`() {
        // given
        val token = testAgents.signIn()
        val contractId = UUID.randomUUID().toString()
        val path = "/my/contracts/$contractId"
        val jsonPath = "/jsonresponses/contract/contractResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, GET, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/contracts/$contractId")
            .then()
            .statusCode(200)
            .body("id", `is`("string"))

        // then
        mockServerClient.verifyMockServerRequest(GET.name, "/my/contracts/$contractId", 1)
    }

    @Test
    fun `given auth token when acceptContract then return response`() {
        // given
        val token = testAgents.signIn()
        val contractId = UUID.randomUUID().toString()
        val path = "/my/contracts/$contractId/accept"
        val jsonPath = "/jsonresponses/contract/acceptContractResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .post("/api/contracts/$contractId/accept")
            .then()
            .statusCode(200)
            .body("id", `is`("string"))

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/contracts/$contractId/accept", 1)
    }

    @Test
    fun `given auth token and deliverRequest when deliverCargo then return response`() {
        // given
        val token = testAgents.signIn()
        val contractId = UUID.randomUUID().toString()
        val body = DeliverContractRequest(UUID.randomUUID().toString(), TradeSymbol.HYDROCARBON.toString(), 1)
        val path = "/my/contracts/$contractId/deliver"
        val jsonPath = "/jsonresponses/contract/deliverContractResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(body)
            .post("/api/contracts/$contractId/deliver-cargo")
            .then()
            .statusCode(200)
            .body("id", `is`("string"))

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/contracts/$contractId/deliver", 1)
    }

    @Test
    fun `given auth token and deliverRequest when deliverCargo and fullfil contract then return response`() {
        // given
        val token = testAgents.signIn()
        val contractId = UUID.randomUUID().toString()
        val body = DeliverContractRequest(UUID.randomUUID().toString(), TradeSymbol.HYDROCARBON.toString(), 1)
        val path = "/my/contracts/$contractId/fulfill"
        val jsonPath = "/jsonresponses/contract/fulfilContractResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        val deliverPath = "/my/contracts/$contractId/deliver"
        val fulfillJsonPath = "/jsonresponses/contract/deliverCompletedContractResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, deliverPath, fulfillJsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(body)
            .post("/api/contracts/$contractId/deliver-cargo")
            .then()
            .statusCode(200)
            .body("id", `is`("string"))

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/contracts/$contractId/deliver", 1)
        mockServerClient.verifyMockServerRequest(POST.name, "/my/contracts/$contractId/fulfill", 1)
    }

    @Test
    fun `given auth token and deliverRequest when deliverCargo with null then return response`() {
        // given
        val token = testAgents.signIn()
        val contractId = UUID.randomUUID().toString()
        val body = DeliverContractRequest(UUID.randomUUID().toString(), TradeSymbol.HYDROCARBON.toString(), 1)
        val path = "/my/contracts/$contractId/deliver"
        val jsonPath = "/jsonresponses/contract/deliverNullContractResponse.json"

        mockExternalQueryWithAuth(mockServerClient, token, POST, path, jsonPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .body(body)
            .post("/api/contracts/$contractId/deliver-cargo")
            .then()
            .statusCode(200)
            .body("id", `is`("string"))

        // then
        mockServerClient.verifyMockServerRequest(POST.name, "/my/contracts/$contractId/deliver", 1)
    }

    @Test
    fun `should fulfill the contract when the player asks for it`() {
        // given
        val token = testAgents.signIn()
        val path = "/my/contracts/contract-1/fulfill"
        mockExternalQueryWithAuth(mockServerClient, token, POST, path, "/jsonresponses/contract/fulfilContractResponse.json")

        // when & then
        given()
            .post("/api/contracts/contract-1/fulfill")
            .then()
            .statusCode(200)
            .body("id", `is`("string"))
    }
}
