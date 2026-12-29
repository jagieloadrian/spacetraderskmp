package com.anjo.spacetradersservice

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class SpaceTradersServiceApplication

fun main(args: Array<String>) {
    runApplication<SpaceTradersServiceApplication>(*args)
}
