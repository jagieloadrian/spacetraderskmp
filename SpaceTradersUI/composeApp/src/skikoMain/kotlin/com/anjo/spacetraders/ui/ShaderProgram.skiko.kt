package com.anjo.spacetraders.ui

import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.asComposeShader
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

actual class ShaderProgram actual constructor(
    source: String,
) {
    private val builder = RuntimeShaderBuilder(RuntimeEffect.makeForShader(source))

    actual fun shader(values: Map<String, FloatArray>): Shader {
        values.forEach { (name, value) -> builder.uniform(name, value) }
        return builder.makeShader().asComposeShader()
    }
}
