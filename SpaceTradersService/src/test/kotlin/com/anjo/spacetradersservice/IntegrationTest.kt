package com.anjo.spacetradersservice

import com.anjo.spacetradersservice.testutils.TestAgents
import com.anjo.spacetradersservice.testutils.TestMockServer
import io.restassured.RestAssured
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration::class, TestSignInConfiguration::class)
abstract class IntegrationTest {

    protected val mockServerClient = TestMockServer.client

    @Autowired
    protected lateinit var testAgents: TestAgents

    @LocalServerPort
    private var port: Int = 0

    @BeforeEach
    fun prepareClients() {
        RestAssured.port = port
        testAgents.signInWithoutAgent()
        mockServerClient.reset()
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun gameApi(registry: DynamicPropertyRegistry) {
            registry.add("app.baseUrl") { TestMockServer.endpoint }
        }
    }
}
