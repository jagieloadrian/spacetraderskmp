package com.anjo.spacetradersservice.configuration

import com.anjo.spacetradersservice.IntegrationTest
import com.anjo.spacetradersservice.generated.infrastructure.RequestMethod
import com.anjo.spacetradersservice.testutils.field
import com.anjo.spacetradersservice.testutils.mockExternalQuery
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.restassured.RestAssured.get
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class ObservabilityTest : IntegrationTest() {
    @ParameterizedTest
    @ValueSource(strings = ["/health/live", "/health/ready"])
    fun `should answer the probe without a sign-in when the service is healthy`(path: String) {
        // when & then
        get(path).then().statusCode(200).field("status") { it shouldBe "UP" }
    }

    @Test
    fun `should expose the game metrics when Prometheus reads them`() {
        // given
        mockExternalQuery(mockServerClient, RequestMethod.GET, "/", "/jsonresponses/statusResponse.json")
        get("/api/status").then().statusCode(200)

        // then
        val metrics = get("/metrics")
        metrics.statusCode shouldBe 200
        metrics.asString() shouldContain "game_requests_seconds_count{method=\"GET\",status=\"200\"}"
        metrics.asString() shouldContain "game_ratelimit_remaining"
    }
}
