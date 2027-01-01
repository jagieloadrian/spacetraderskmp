package com.anjo.spacetradersservice.configuration

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod
import com.anjo.spacetradersservice.testutils.mockExternalQuery
import io.restassured.RestAssured.get
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class ObservabilityTest : IntegrationTest() {
    @ParameterizedTest
    @ValueSource(strings = ["/health/live", "/health/ready"])
    fun `should answer the probe without a sign-in when the service is healthy`(path: String) {
        // when & then
        get(path).then().statusCode(200).body("status", equalTo("UP"))
    }

    @Test
    fun `should expose the game metrics when Prometheus reads them`() {
        // given
        mockExternalQuery(mockServerClient, RequestMethod.GET, "/", "/jsonresponses/statusResponse.json")
        get("/api/status").then().statusCode(200)

        // then
        get("/actuator/prometheus")
            .then()
            .statusCode(200)
            .body(containsString("game_requests_seconds_count{method=\"GET\",status=\"200\"}"))
            .body(containsString("game_ratelimit_remaining"))
    }
}
