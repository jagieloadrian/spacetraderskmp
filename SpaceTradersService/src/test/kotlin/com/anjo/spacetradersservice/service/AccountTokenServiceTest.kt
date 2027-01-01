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
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.getPosixFilePermissions
import kotlin.io.path.writeText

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

    @Test
    fun `should accept a token written by hand when it ends with a new line`() =
        runTest {
            // given
            directory.resolve("token").writeText("by.hand\n")

            // when & then
            service().find() shouldBe "by.hand"
        }

    @Test
    fun `should report no token when the file is blank`() =
        runTest {
            // given
            directory.resolve("token").writeText(" \n")

            // when & then
            service().find() shouldBe null
        }

    @Test
    fun `should hide the file from other users when the token is saved`() =
        runTest {
            // given
            directory.resolve("token").writeText("old")

            // when
            service().save("new")

            // then
            directory.resolve("token").getPosixFilePermissions().let(PosixFilePermissions::toString) shouldBe "rw-------"
        }

    private fun service(configured: String = "") =
        AccountTokenService(
            AppProperties(baseUrl = "", accountToken = configured, accountTokenFile = directory.resolve("token"), tokenKey = ""),
        )
}
