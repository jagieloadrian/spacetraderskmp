package com.anjo.spacetradersservice

import com.anjo.spacetradersservice.repository.RegisteredAgentRepository
import com.anjo.spacetradersservice.service.TokenCipher
import com.anjo.spacetradersservice.testutils.TestAgents
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder
import reactor.core.publisher.Mono

@TestConfiguration(proxyBeanMethods = false)
class TestSignInConfiguration {
    @Bean
    fun testJwtDecoder() =
        ReactiveJwtDecoder { token ->
            Mono.just(
                Jwt
                    .withTokenValue(token)
                    .header("alg", "none")
                    .subject(token)
                    .claim("groups", listOf("spacetraders-user"))
                    .build(),
            )
        }

    @Bean
    fun testAgents(
        repository: RegisteredAgentRepository,
        tokenCipher: TokenCipher,
    ) = TestAgents(repository, tokenCipher)
}
