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

fun credits(value: Long) = "${formatNumber(value)} credits"

fun readable(symbol: String) =
    symbol
        .lowercase()
        .replace('_', ' ')
        .replaceFirstChar(Char::uppercase)
        .replace(Regex("\\bi+$")) { it.value.uppercase() }

fun readableInline(symbol: String) = readable(symbol).replaceFirstChar(Char::lowercase)
