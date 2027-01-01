package com.anjo.spacetraders.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.anjo.spacetraders.announceLanguage
import com.anjo.spacetraders.loadSetting
import com.anjo.spacetraders.saveSetting
import com.anjo.spacetraders.systemLanguage

private const val LANGUAGE_SETTING = "language"
private val PLACEHOLDER = Regex("""\{\d}""")
private val GRADE = Regex("_(I+)$")
private val CREDITS = Regex("(\\d+) credits")

enum class Language(
    val code: String,
    val label: String,
    val messages: Map<String, String> = emptyMap(),
    val gameMessages: Map<String, String> = emptyMap(),
    val symbols: Map<String, String> = emptyMap(),
) {
    ENGLISH("en", "English"),
    POLISH("pl", "Polski", POLISH_MESSAGES, POLISH_GAME_MESSAGES, POLISH_SYMBOLS),
    ;

    private val patterns by lazy {
        gameMessages.entries
            .sortedByDescending { it.key.length }
            .map { (source, target) -> Regex(source.split(PLACEHOLDER).joinToString("(.+?)") { Regex.escape(it) }) to target }
    }

    fun gameMessage(text: String): String {
        gameMessages[text]?.let { return it }
        return patterns.firstNotNullOfOrNull { (pattern, target) ->
            pattern.matchEntire(text)?.let { match -> fill(target, match.groupValues.drop(1).map(::argument)) }
        } ?: text
    }

    fun symbol(symbol: String): String? {
        symbols[symbol]?.let { return it }
        val grade = GRADE.find(symbol) ?: return null
        return symbols[symbol.removeSuffix(grade.value)]?.let { "$it ${grade.groupValues[1]}" }
    }

    private fun argument(value: String): String {
        CREDITS.matchEntire(value)?.let { return credits(it.groupValues[1].toLong()) }
        return symbol(value)?.replaceFirstChar(Char::lowercase) ?: gameMessage(value)
    }

    companion object {
        fun ofCode(code: String?) = entries.firstOrNull { it.code == code }
    }
}

var language by mutableStateOf(Language.ENGLISH)
    private set

fun restoreLanguage() {
    language = Language.ofCode(loadSetting(LANGUAGE_SETTING)) ?: Language.ofCode(systemLanguage()) ?: Language.ENGLISH
    announceLanguage(language.code)
}

fun chooseLanguage(chosen: Language) {
    language = chosen
    announceLanguage(chosen.code)
    saveSetting(LANGUAGE_SETTING, chosen.code)
}

fun tr(
    text: String,
    vararg values: Any,
) = fill(language.messages[text] ?: text, values.map(Any::toString))

fun trGame(text: String) = language.gameMessage(text)

fun nameOf(
    symbol: String,
    name: String,
) = language.symbol(symbol) ?: name

private fun fill(
    template: String,
    values: List<String>,
) = values.foldIndexed(template) { index, text, value -> text.replace("{$index}", value) }
