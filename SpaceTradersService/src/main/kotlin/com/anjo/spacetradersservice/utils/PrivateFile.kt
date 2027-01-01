package com.anjo.spacetradersservice.utils

import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.createFile
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.setPosixFilePermissions
import kotlin.io.path.writeText

private val OWNER_ONLY = PosixFilePermissions.fromString("rw-------")

fun Path.readSecret(): String? = takeIf { it.exists() }?.readText()?.trim()?.ifEmpty { null }

fun Path.writeSecret(secret: String) {
    if ("posix" in fileSystem.supportedFileAttributeViews()) {
        if (exists()) setPosixFilePermissions(OWNER_ONLY) else createFile(PosixFilePermissions.asFileAttribute(OWNER_ONLY))
    }
    writeText(secret)
}
