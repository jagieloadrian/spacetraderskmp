package com.anjo.spacetradersservice.configuration

import com.anjo.spacetradersservice.IntegrationTest
import io.restassured.RestAssured.get
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class HealthTest : IntegrationTest() {

    @ParameterizedTest
    @ValueSource(strings = ["/health/live", "/health/ready"])
    fun `should answer the probe without a sign-in when the service is healthy`(path: String) {
        get(path).then().statusCode(200).body("status", equalTo("UP"))
    }
}
