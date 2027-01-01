package com.anjo.spacetraders.ui

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldMatch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test

private val TRANSLATED = Regex("""\btr\(\s*"((?:[^"\\]|\\.)*)"""")
private val PLACEHOLDER = Regex("""\{\d}""")
private val SHOWN_SYMBOLS =
    listOf("TradeSymbol", "WaypointTraitSymbol", "WaypointType", "SystemType", "ShipRole", "ShipType", "ShipNavFlightMode", "SupplyLevel")

class LanguageTest {
    @AfterTest
    fun restore() = chooseLanguage(Language.ENGLISH)

    @Test
    fun `should have a Polish text when the code shows an English one`() {
        // given
        val sources = File("src").walk().filter { it.extension == "kt" && "Test" !in it.path }
        val texts = sources.flatMap { file -> TRANSLATED.findAll(file.readText()).map { it.groupValues[1] } }.toSet()

        // when & then
        (texts - POLISH_MESSAGES.keys).shouldBeEmpty()
        (POLISH_MESSAGES.keys - texts).shouldBeEmpty()
    }

    @Test
    fun `should keep every value of a message when it is translated`() {
        val lost = POLISH_MESSAGES.filter { (source, target) -> placeholders(source) != placeholders(target) }

        // when & then
        lost.keys.shouldBeEmpty()
    }

    @Test
    fun `should know every game symbol when the specification lists it`() {
        // given
        val specification = Json.parseToJsonElement(File("../../docs/reference/SpaceTraders-2.3.0.json").readText())
        val schemas = specification.field("components").field("schemas")
        val symbols =
            SHOWN_SYMBOLS.flatMap { name ->
                schemas
                    .field(name)
                    .field("enum")
                    .jsonArray
                    .map { it.jsonPrimitive.content }
            }

        // when & then
        symbols.filter { Language.POLISH.symbol(it) == null }.shouldBeEmpty()
    }

    @Test
    fun `should use only letters of the title font when a title is Polish`() {
        // when & then
        listOf("Home", "Contracts", "Fleet", "Map", "Shipyards", "Mining", "Galaxy", "1 day {0}", "{0} days {1}").forEach {
            POLISH_MESSAGES.getValue(it) shouldMatch Regex("[A-Za-z0-9\u00f3 {}]+")
        }
    }

    @Test
    fun `should translate the values when the game sends a message`() {
        // given
        chooseLanguage(Language.POLISH)

        // when & then
        trGame("Extracted 5 IRON_ORE, cargo 25 of 80") shouldBe "Wydobyto: ruda \u017celaza, 5 szt., \u0142adunek 25 z 80"
        trGame("Bought 5 FUEL for 3 credits to sell at X1-A-B") shouldBe "Kupiono: paliwo, 5 szt. za 3 kredyty, na sprzeda\u017c w X1-A-B"
        trGame("The game refused: Ship ORION-1 must be docked") shouldBe "Gra odm\u00f3wi\u0142a: ORION-1 musi by\u0107 w doku"
        trGame("A message that nobody translated") shouldBe "A message that nobody translated"
    }

    @Test
    fun `should decline credits when the number changes in Polish`() {
        // given
        chooseLanguage(Language.POLISH)

        // when & then
        listOf(1L, 3L, 5L, 12L, 22L, 112L).map { credits(it).substringAfter(' ') } shouldBe
            listOf("kredyt", "kredyty", "kredyt\u00f3w", "kredyt\u00f3w", "kredyty", "kredyt\u00f3w")
    }
}

private fun placeholders(text: String) = PLACEHOLDER.findAll(text).map { it.value }.toSet()

private fun JsonElement.field(name: String) = jsonObject.getValue(name)
