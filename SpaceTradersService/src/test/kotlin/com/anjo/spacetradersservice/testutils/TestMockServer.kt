package com.anjo.spacetradersservice.testutils

import org.mockserver.client.MockServerClient
import org.testcontainers.mockserver.MockServerContainer
import org.testcontainers.utility.DockerImageName

object TestMockServer {
    private val container =
        MockServerContainer(DockerImageName.parse("mockserver/mockserver:9.4.1")).also { it.start() }

    val endpoint: String = container.endpoint
    val client = MockServerClient(container.host, container.serverPort)
}
