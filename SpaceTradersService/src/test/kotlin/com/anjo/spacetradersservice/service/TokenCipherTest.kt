package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.configuration.AppProperties
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.util.Base64
import kotlin.test.Test

class TokenCipherTest {

    private val cipher = cipherWithKey(Base64.getEncoder().encodeToString(ByteArray(32) { it.toByte() }))

    @Test
    fun `should restore the token when it was encrypted`() {
        // given
        val input = "agent-token"

        // when
        val result = cipher.decrypt(cipher.encrypt(input))

        // then
        result shouldBe input
    }

    @Test
    fun `should produce different ciphertexts when the same token is encrypted twice`() {
        // when & then
        cipher.encrypt("agent-token") shouldNotBe cipher.encrypt("agent-token")
    }

    @Test
    fun `should reject the token when it was modified`() {
        // given
        val bytes = Base64.getDecoder().decode(cipher.encrypt("agent-token"))
        bytes[bytes.lastIndex] = (bytes.last() + 1).toByte()

        // when & then
        shouldThrow<IllegalStateException> { cipher.decrypt(Base64.getEncoder().encodeToString(bytes)) }
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "not base64!", "c2hvcnQ="])
    fun `should fail when the key is not 32 bytes in Base64`(key: String) {
        // when & then
        shouldThrow<IllegalArgumentException> { cipherWithKey(key) }
    }

    private fun cipherWithKey(key: String) = TokenCipher(AppProperties(baseUrl = "", tokenKey = key))
}
