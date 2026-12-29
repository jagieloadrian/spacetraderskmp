package com.anjo.spacetradersservice

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpHeaders
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder
import org.springframework.web.server.WebFilter
import reactor.core.publisher.Mono

@Configuration
@Profile("local")
class LocalSignInConfiguration {
    @Bean
    fun localJwtDecoder(
        @Value("\${local.user.sub}") sub: String,
        @Value("\${local.user.groups}") groups: List<String>,
    ) = ReactiveJwtDecoder { token ->
        Mono.just(
            Jwt
                .withTokenValue(token)
                .header("alg", "none")
                .subject(sub)
                .claim("groups", groups)
                .build(),
        )
    }

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    fun localSignInFilter() =
        WebFilter { exchange, chain ->
            chain.filter(exchange.mutate().request { it.header(HttpHeaders.AUTHORIZATION, "Bearer local") }.build())
        }
}
