package com.anjo.spacetradersservice.controller

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod.GET
import com.anjo.spacetradersservice.testutils.mockExternalQuery
import com.anjo.spacetradersservice.testutils.verifyMockServerRequest
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import kotlinx.coroutines.test.runTest
import org.hamcrest.CoreMatchers.`is`
import kotlin.test.Test

class StatusControllerTest : IntegrationTest() {
    @Test
    fun `given mockResponse when call api getStatus then return Status`(): Unit =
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
                .body("status", `is`("string"))

            // then
            mockServerClient.verifyMockServerRequest(GET.name, "/", 1)
        }
}
