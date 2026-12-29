package com.anjo.spacetradersservice.service

import com.anjo.spacetradersservice.configuration.AppProperties
import org.springframework.security.crypto.encrypt.AesBytesEncryptor
import org.springframework.security.crypto.encrypt.AesBytesEncryptor.CipherAlgorithm
import org.springframework.security.crypto.keygen.KeyGenerators
import org.springframework.stereotype.Component
import java.util.Base64
import javax.crypto.spec.SecretKeySpec

private const val KEY_BYTES = 32
private const val IV_BYTES = 16

@Component
class TokenCipher(properties: AppProperties) {

    private val encryptor = AesBytesEncryptor(
        SecretKeySpec(decodeKey(properties.tokenKey), "AES"),
        KeyGenerators.secureRandom(IV_BYTES),
        CipherAlgorithm.GCM,
    )

    fun encrypt(token: String): String = Base64.getEncoder().encodeToString(encryptor.encrypt(token.toByteArray()))

    fun decrypt(encryptedToken: String): String = String(encryptor.decrypt(Base64.getDecoder().decode(encryptedToken)))

    private fun decodeKey(key: String): ByteArray =
        try {
            Base64.getDecoder().decode(key)
        } catch (_: IllegalArgumentException) {
            byteArrayOf()
        }.also { require(it.size == KEY_BYTES) { "SPACETRADERS_TOKEN_KEY must be 32 bytes in Base64" } }
}
