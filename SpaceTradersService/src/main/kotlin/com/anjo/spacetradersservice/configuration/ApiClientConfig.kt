package com.anjo.spacetradersservice.configuration

import com.anjo.spacetradersservice.generated.apis.AgentsApi
import com.anjo.spacetradersservice.generated.apis.ContractsApi
import com.anjo.spacetradersservice.generated.apis.DataApi
import com.anjo.spacetradersservice.generated.apis.FactionsApi
import com.anjo.spacetradersservice.generated.apis.FleetApi
import com.anjo.spacetradersservice.generated.apis.GlobalApi
import com.anjo.spacetradersservice.generated.apis.SystemsApi
import com.anjo.spacetradersservice.generated.infrastructure.Serializer
import com.anjo.spacetradersservice.service.GameRateLimiter
import com.anjo.spacetradersservice.service.GameRequestFilter
import io.netty.channel.ChannelOption
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.reactive.ReactorClientHttpConnector
import org.springframework.http.codec.json.Jackson2JsonDecoder
import org.springframework.http.codec.json.Jackson2JsonEncoder
import org.springframework.web.reactive.function.client.WebClient
import reactor.netty.http.client.HttpClient
import java.time.Clock
import java.time.Duration

private const val CONNECT_TIMEOUT_MILLIS = 5_000
private val RESPONSE_TIMEOUT = Duration.ofSeconds(30)

@Configuration
class ApiClientConfig {

    @Bean
    fun gameWebClient(properties: AppProperties): WebClient {
        val httpClient = HttpClient.create()
            .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MILLIS)
            .responseTimeout(RESPONSE_TIMEOUT)
        return WebClient.builder()
            .baseUrl(properties.baseUrl)
            .clientConnector(ReactorClientHttpConnector(httpClient))
            .codecs {
                it.defaultCodecs().jackson2JsonEncoder(Jackson2JsonEncoder(Serializer.jacksonObjectMapper))
                it.defaultCodecs().jackson2JsonDecoder(Jackson2JsonDecoder(Serializer.jacksonObjectMapper))
            }
            .filter(GameRequestFilter(GameRateLimiter(), Clock.systemUTC()))
            .build()
    }

    @Bean
    fun agentsApi(gameWebClient: WebClient) = AgentsApi(gameWebClient)

    @Bean
    fun systemsApi(gameWebClient: WebClient) = SystemsApi(gameWebClient)

    @Bean
    fun globalApi(gameWebClient: WebClient) = GlobalApi(gameWebClient)

    @Bean
    fun dataApi(gameWebClient: WebClient) = DataApi(gameWebClient)

    @Bean
    fun contractsApi(gameWebClient: WebClient) = ContractsApi(gameWebClient)

    @Bean
    fun factionsApi(gameWebClient: WebClient) = FactionsApi(gameWebClient)

    @Bean
    fun fleetApi(gameWebClient: WebClient) = FleetApi(gameWebClient)
}
