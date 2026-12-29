package com.anjo.spacetradersservice.testutils

import tools.jackson.databind.json.JsonMapper

object Mapper {
    private val objectMapper = JsonMapper.builder()
            .findAndAddModules()
            .build()

    fun writeAsString(value: Any) : String {
        return objectMapper.writeValueAsString(value)
    }
}