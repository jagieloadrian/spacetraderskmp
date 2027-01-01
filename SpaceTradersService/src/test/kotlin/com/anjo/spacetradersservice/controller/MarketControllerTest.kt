package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.testutils.field
import com.anjo.spacetradersservice.testutils.mockExternalQueryWithAuth
import com.anjo.spacetradersservice.testutils.verifyMockServerRequest
import io.kotest.matchers.shouldBe
import io.restassured.RestAssured.given
import kotlin.test.Test

class MarketControllerTest : IntegrationTest() {
    @Test
    fun `should return supply chain when the game responds`() {
        // given
        val token = testAgents.signIn()
        val path = "/market/supply-chain"
        mockExternalQueryWithAuth(mockServerClient, token, GET, path, "/jsonresponses/supplyChainResponse.json")

        // when
        given()
            .get("/api/market/supply-chain")
            .then()
            .statusCode(200)
            .field("LIQUID_HYDROGEN[0]") { it shouldBe "MACHINERY" }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, path, 1)
    }
}
