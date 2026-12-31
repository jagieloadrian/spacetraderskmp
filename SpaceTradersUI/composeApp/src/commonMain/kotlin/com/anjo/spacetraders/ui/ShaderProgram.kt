package com.anjo.spacetraders.ui

import androidx.compose.ui.graphics.Shader

expect class ShaderProgram(
    source: String,
) {
    fun shader(values: Map<String, FloatArray>): Shader
}
