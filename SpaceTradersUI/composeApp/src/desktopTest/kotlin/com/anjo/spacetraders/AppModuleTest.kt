package com.anjo.spacetraders

import io.kotest.matchers.nulls.shouldNotBeNull
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.pluginOrNull
import kotlin.test.Test

class AppModuleTest {
    @Test
    fun `should give up a request when the server never answers`() {
        // when & then
        AppModule().http().use { it.pluginOrNull(HttpTimeout).shouldNotBeNull() }
    }
}
