package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.configuration.AppProperties
import com.anjo.spacetradersservice.exception.NonValidActionException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.nio.file.Path

class AccountTokenServiceTest {
    @TempDir
    private lateinit var directory: Path

    @Test
    fun `should keep the saved token when the service starts again`() =
        runTest {
            // given
            service().find() shouldBe null

            // when
            service().save("first.token")
            service().save("second.token")

            // then
            service().find() shouldBe "second.token"
        }

    @Test
    fun `should refuse a new token when the configuration sets one`() =
        runTest {
            // given
            val service = service(configured = "configured")

            // when & then
            shouldThrow<NonValidActionException> { service.save("other") }
            service.find() shouldBe "configured"
            service.editable shouldBe false
        }

    @Test
    fun `should refuse a token when no file is configured`() =
        runTest {
            // given
            val service = AccountTokenService(AppProperties(baseUrl = "", tokenKey = ""))

            // when & then
            shouldThrow<NonValidActionException> { service.save("token") }
            service.find() shouldBe null
        }

    @ParameterizedTest
    @ValueSource(strings = ["", "two words", "line\nbreak"])
    fun `should refuse the token when it has other characters than a token`(token: String) =
        runTest {
            // when & then
            shouldThrow<NonValidActionException> { service().save(token) }
            service().find() shouldBe null
        }

    private fun service(configured: String = "") =
        AccountTokenService(
            AppProperties(baseUrl = "", accountToken = configured, accountTokenFile = directory.resolve("token"), tokenKey = ""),
        )
}
