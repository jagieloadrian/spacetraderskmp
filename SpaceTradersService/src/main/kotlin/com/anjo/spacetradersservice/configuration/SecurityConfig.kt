package com.anjo.spacetradersservice.configuration

import com.anjo.spacetradersservice.exception.handler.titleOf
import com.anjo.spacetradersservice.model.dto.ErrorBody
import io.swagger.v3.oas.annotations.OpenAPIDefinition
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.security.SecurityScheme
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity
import org.springframework.security.config.web.server.ServerHttpSecurity
import org.springframework.security.config.web.server.invoke
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter
import org.springframework.security.web.server.SecurityWebFilterChain
import org.springframework.security.web.server.ServerAuthenticationEntryPoint
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.reactive.CorsConfigurationSource
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource
import org.springframework.web.server.ServerWebExchange
import reactor.core.publisher.Mono
import tools.jackson.databind.ObjectMapper

private const val USER_ROLE = "spacetraders-user"
private val ALLOWED_METHODS = listOf(HttpMethod.GET, HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE)
private const val BEARER_SCHEME = "bearer"
private val PUBLIC_PATHS =
    listOf("/metrics", "/health", "/health/*", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**", "/webjars/**")

@Configuration
@EnableWebFluxSecurity
@OpenAPIDefinition(security = [SecurityRequirement(name = BEARER_SCHEME)])
@SecurityScheme(name = BEARER_SCHEME, type = SecuritySchemeType.HTTP, scheme = BEARER_SCHEME, bearerFormat = "JWT")
class SecurityConfig(
    private val properties: AppProperties,
    private val objectMapper: ObjectMapper,
    @Value("\${spring.security.oauth2.resourceserver.jwt.issuer-uri}") issuerUri: String,
    @Value("\${spring.security.oauth2.resourceserver.jwt.audiences}") audience: String,
) {
    init {
        require(issuerUri.isNotBlank() && audience.isNotBlank()) { "OIDC issuer and audience must be configured" }
    }

    @Bean
    fun securityFilterChain(http: ServerHttpSecurity): SecurityWebFilterChain {
        val unauthorized =
            ServerAuthenticationEntryPoint { exchange, _ ->
                exchange.response.headers.set(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                writeError(exchange, HttpStatus.UNAUTHORIZED, "Sign in is required")
            }
        val forbidden =
            ServerAccessDeniedHandler { exchange, _ ->
                writeError(exchange, HttpStatus.FORBIDDEN, "Role $USER_ROLE is required")
            }
        return http {
            csrf { disable() }
            cors { configurationSource = corsSource() }
            authorizeExchange {
                PUBLIC_PATHS.forEach { authorize(it, permitAll) }
                authorize("/api/**", hasRole(USER_ROLE))
                authorize(anyExchange, denyAll)
            }
            oauth2ResourceServer {
                authenticationEntryPoint = unauthorized
                accessDeniedHandler = forbidden
                jwt { jwtAuthenticationConverter = groupsConverter() }
            }
            exceptionHandling {
                authenticationEntryPoint = unauthorized
                accessDeniedHandler = forbidden
            }
        }
    }

    private fun corsSource(): CorsConfigurationSource {
        val cors =
            CorsConfiguration().apply {
                allowedOrigins = properties.allowedOrigins
                allowedMethods =
                    ALLOWED_METHODS.map { it.name() }
                allowedHeaders = listOf(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE)
            }
        return UrlBasedCorsConfigurationSource().apply { registerCorsConfiguration("/api/**", cors) }
    }

    private fun groupsConverter(): ReactiveJwtAuthenticationConverterAdapter {
        val authorities =
            JwtGrantedAuthoritiesConverter().apply {
                setAuthoritiesClaimName("groups")
                setAuthorityPrefix("ROLE_")
            }
        val converter = JwtAuthenticationConverter().apply { setJwtGrantedAuthoritiesConverter(authorities) }
        return ReactiveJwtAuthenticationConverterAdapter(converter)
    }

    private fun writeError(
        exchange: ServerWebExchange,
        status: HttpStatus,
        message: String,
    ): Mono<Void> {
        val response = exchange.response
        response.statusCode = status
        response.headers.contentType = MediaType.APPLICATION_JSON
        val body = objectMapper.writeValueAsBytes(ErrorBody(titleOf(status), message))
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)))
    }
}
