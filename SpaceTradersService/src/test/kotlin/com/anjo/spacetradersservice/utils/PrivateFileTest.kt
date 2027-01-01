package com.anjo.spacetradersservice.utils

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.getPosixFilePermissions
import kotlin.io.path.setPosixFilePermissions
import kotlin.io.path.writeText
import kotlin.test.Test

class PrivateFileTest {
    @Test
    fun `should hide the secret from other users when an older version left the file open`(
        @TempDir folder: Path,
    ) {
        // given
        val file = folder.resolve("token-key")
        file.writeText("secret")
        file.setPosixFilePermissions(PosixFilePermissions.fromString("rw-r--r--"))

        // when
        val secret = file.readSecret()

        // then
        secret shouldBe "secret"
        PosixFilePermissions.toString(file.getPosixFilePermissions()) shouldBe "rw-------"
    }
}
