package com.anjo.spacetraders.ui

private const val GROUP = 3
private const val SEPARATOR = "\u00A0"

fun formatNumber(value: Long): String {
    val digits = value.toString().removePrefix("-")
    val grouped =
        digits
            .reversed()
            .chunked(GROUP)
            .joinToString(SEPARATOR) { it }
            .reversed()
    return if (value < 0) "-$grouped" else grouped
}

fun credits(value: Long): String {
    val word =
        when (language) {
            Language.POLISH -> polishPlural(value, "kredyt", "kredyty", "kredytów")
            Language.ENGLISH -> if (value == 1L) "credit" else "credits"
        }
    return "${formatNumber(value)} $word"
}

fun polishPlural(
    value: Long,
    one: String,
    few: String,
    many: String,
) = when {
    value == 1L -> one
    value % 10 in 2..4 && value % 100 !in 12..14 -> few
    else -> many
}

fun readable(symbol: String) =
    language.symbol(symbol) ?: symbol
        .lowercase()
        .replace('_', ' ')
        .replaceFirstChar(Char::uppercase)
        .replace(Regex("\\bi+$")) { it.value.uppercase() }

fun readableInline(symbol: String) = readable(symbol).replaceFirstChar(Char::lowercase)
