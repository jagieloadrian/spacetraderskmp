package com.anjo.spacetradersservice

import com.anjo.spacetradersservice.configuration.ErrorWriter
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.security.config.web.server.ServerHttpSecurity
import org.springframework.security.config.web.server.invoke
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder
import org.springframework.security.web.server.SecurityWebFilterChain
import org.springframework.security.web.server.util.matcher.NegatedServerWebExchangeMatcher
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers.pathMatchers
import org.springframework.web.server.WebFilter
import reactor.core.publisher.Mono

private val LOCAL_HOSTS = setOf("localhost", "127.0.0.1", "[::1]")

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
    fun localSignInFilter(errors: ErrorWriter) =
        WebFilter { exchange, chain ->
            if (exchange.request.uri.host in LOCAL_HOSTS) {
                chain.filter(exchange.mutate().request { it.header(HttpHeaders.AUTHORIZATION, "Bearer local") }.build())
            } else {
                errors.write(exchange, HttpStatus.FORBIDDEN, "The game answers only on this computer")
            }
        }

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    fun webPageFilterChain(http: ServerHttpSecurity): SecurityWebFilterChain =
        http {
            securityMatcher(NegatedServerWebExchangeMatcher(pathMatchers("/api/**")))
            csrf { disable() }
            authorizeExchange { authorize(anyExchange, permitAll) }
        }
}
