package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.testutils.field
import com.anjo.spacetradersservice.testutils.mockExternalQuery
import com.anjo.spacetradersservice.testutils.verifyMockServerRequest
import io.kotest.matchers.shouldBe
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class StatusControllerTest : IntegrationTest() {
    @Test
    fun `should return the status when getStatus is called`(): Unit =
        runTest {
            // given
            val jsonPath = "/jsonresponses/statusResponse.json"
            mockExternalQuery(mockServerClient, GET, "/", jsonPath)

            // when
            given()
                .contentType(ContentType.JSON)
                .get("/api/status")
                .then()
                .statusCode(200)
                .field("status") { it shouldBe "string" }

            // then
            mockServerClient.verifyMockServerRequest(GET.name, "/", 1)
        }
}
