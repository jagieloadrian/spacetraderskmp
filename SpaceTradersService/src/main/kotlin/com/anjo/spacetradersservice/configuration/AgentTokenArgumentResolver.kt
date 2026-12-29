package com.anjo.spacetradersservice.configuration

import com.anjo.spacetradersservice.service.RegisteredAgentService
import kotlinx.coroutines.reactor.mono
import org.springdoc.core.utils.SpringDocUtils
import org.springframework.context.annotation.Configuration
import org.springframework.core.MethodParameter
import org.springframework.web.reactive.BindingContext
import org.springframework.web.reactive.config.WebFluxConfigurer
import org.springframework.web.reactive.result.method.HandlerMethodArgumentResolver
import org.springframework.web.reactive.result.method.annotation.ArgumentResolverConfigurer
import org.springframework.web.server.ServerWebExchange
import reactor.core.publisher.Mono
import java.security.Principal

@Configuration
class AgentTokenArgumentResolver(
    private val registeredAgentService: RegisteredAgentService,
) : HandlerMethodArgumentResolver, WebFluxConfigurer {

    init {
        SpringDocUtils.getConfig().addAnnotationsToIgnore(AgentToken::class.java)
    }

    override fun configureArgumentResolvers(configurer: ArgumentResolverConfigurer) {
        configurer.addCustomResolver(this)
    }

    override fun supportsParameter(parameter: MethodParameter): Boolean =
        parameter.hasParameterAnnotation(AgentToken::class.java)

    override fun resolveArgument(
        parameter: MethodParameter,
        bindingContext: BindingContext,
        exchange: ServerWebExchange,
    ): Mono<Any> =
        exchange.getPrincipal<Principal>().flatMap {
            mono {
                if (parameter.isOptional) {
                    registeredAgentService.findActiveToken(it.name)
                } else {
                    registeredAgentService.getActiveToken(it.name)
                }
            }
        }
}
