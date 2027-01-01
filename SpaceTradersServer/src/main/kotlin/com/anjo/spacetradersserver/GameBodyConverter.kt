package com.anjo.spacetradersserver

import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent
import io.ktor.serialization.ContentConverter
import io.ktor.util.reflect.TypeInfo
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.charsets.Charset
import io.ktor.utils.io.core.readText
import io.ktor.utils.io.readBuffer
import kotlinx.serialization.serializer

private const val MAX_BODY_BYTES = 65_536L

object GameBodyConverter : ContentConverter {
    override suspend fun serialize(
        contentType: ContentType,
        charset: Charset,
        typeInfo: TypeInfo,
        value: Any?,
    ): OutgoingContent? = null

    override suspend fun deserialize(
        charset: Charset,
        typeInfo: TypeInfo,
        content: ByteReadChannel,
    ): Any? {
        val text = content.readBuffer(MAX_BODY_BYTES).readText(charset).ifBlank { "{}" }
        return gameJson.decodeFromString(serializer(checkNotNull(typeInfo.kotlinType)), text)
    }
}
