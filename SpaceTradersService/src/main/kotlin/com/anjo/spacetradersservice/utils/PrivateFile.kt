package com.anjo.spacetradersservice.utils

import io.github.oshai.kotlinlogging.KotlinLogging
import java.nio.file.FileSystemException
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.createFile
import kotlin.io.path.exists
import kotlin.io.path.getPosixFilePermissions
import kotlin.io.path.readText
import kotlin.io.path.setPosixFilePermissions
import kotlin.io.path.writeText

private val logger = KotlinLogging.logger {}

private val OWNER_ONLY = PosixFilePermissions.fromString("rw-------")

fun Path.readSecret(): String? {
    if (!exists()) return null
    try {
        hideFromOthers()
    } catch (e: FileSystemException) {
        logger.warn(e) { "Could not hide the file $this from other users" }
    }
    return readText().trim().ifEmpty { null }
}

fun Path.writeSecret(secret: String) {
    if (exists()) {
        hideFromOthers()
    } else if (isPosix()) {
        createFile(PosixFilePermissions.asFileAttribute(OWNER_ONLY))
    }
    writeText(secret)
}

private fun Path.isPosix() = "posix" in fileSystem.supportedFileAttributeViews()

private fun Path.hideFromOthers() {
    if (isPosix() && !OWNER_ONLY.containsAll(getPosixFilePermissions())) setPosixFilePermissions(OWNER_ONLY)
}
