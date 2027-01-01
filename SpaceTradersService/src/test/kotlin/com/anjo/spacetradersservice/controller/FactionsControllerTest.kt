package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.testutils.field
import com.anjo.spacetradersservice.testutils.mockExternalQuery
import com.anjo.spacetradersservice.testutils.verifyMockServerRequest
import io.kotest.matchers.shouldNotBe
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import kotlin.test.Test

class FactionsControllerTest : IntegrationTest() {
    @Test
    fun `should return the response when getAllFactions is called`() {
        // given
        val path = "/factions"
        val jsnoPath = "/jsonresponses/factionsResponse.json"

        mockExternalQuery(mockServerClient, GET, path, jsnoPath)

        // when
        given()
            .contentType(ContentType.JSON)
            .get("/api/factions")
            .then()
            .statusCode(200)
            .field("data") { it shouldNotBe null }
            .field("meta") { it shouldNotBe null }

        // then
        mockServerClient.verifyMockServerRequest(GET.name, "/factions", 1)
    }
}
