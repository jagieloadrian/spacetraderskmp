package com.anjo.spacetradersserver

import com.networknt.schema.InputFormat
import com.networknt.schema.SchemaRegistry
import com.networknt.schema.SpecificationVersion
import io.kotest.matchers.maps.shouldContainKey
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File

private val METHODS = setOf("get", "post", "patch", "put", "delete")
private val SPECIFICATION = gameJson.parseToJsonElement(File("../docs/reference/SpaceTraders-2.3.0.json").readText()).jsonObject
private val REGISTRY = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)

private data class Operation(
    val name: String,
    val path: Regex,
    val responses: JsonObject,
)

private val OPERATIONS =
    SPECIFICATION.getValue("paths").jsonObject.flatMap { (path, methods) ->
        methods.jsonObject.filterKeys { it in METHODS }.map { (method, operation) ->
            val pattern = Regex(path.replace(Regex("\\{[^}]+}"), "[^/]+"))
            Operation("${method.uppercase()} $path", pattern, operation.jsonObject.getValue("responses").jsonObject)
        }
    }

class Specification {
    private val checked = mutableSetOf<String>()
    val problems = mutableListOf<String>()
    val unchecked get() = OPERATIONS.map { it.name } - checked

    fun check(
        method: String,
        path: String,
        reply: Reply,
    ) {
        val plain = path.substringBefore('?')
        val matching = OPERATIONS.filter { it.name.startsWith("$method ") && it.path.matches(plain) }
        val operation = matching.minBy { it.name.count { letter -> letter == '{' } }
        operation.responses shouldContainKey "${reply.status}"
        checked += operation.name
        if (reply.status == 204) return
        val schema =
            operation.responses
                .getValue("${reply.status}")
                .jsonObject
                .getValue("content")
                .jsonObject
                .getValue("application/json")
                .jsonObject
                .getValue("schema")
                .jsonObject
        val complete = JsonObject(schema + ("components" to SPECIFICATION.getValue("components")))
        problems +=
            REGISTRY
                .getSchema(complete.toString(), InputFormat.JSON)
                .validate(reply.text, InputFormat.JSON)
                .map { "${operation.name}: $it".replace(Regex("/\\d+"), "/n") }
    }
}
