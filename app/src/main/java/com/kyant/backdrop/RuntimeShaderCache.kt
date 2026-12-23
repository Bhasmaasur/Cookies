// Vendored from Kyant0/AndroidLiquidGlass "backdrop" 2.0.2, Copyright 2025 Kyant0, Apache License 2.0.
package com.kyant.backdrop

import org.intellij.lang.annotations.Language

sealed interface RuntimeShaderCache {

    fun obtainRuntimeShader(key: String, @Language("AGSL") string: String): RuntimeShader
}

internal class RuntimeShaderCacheImpl : RuntimeShaderCache {

    private val runtimeShaders = mutableMapOf<String, RuntimeShader>()

    override fun obtainRuntimeShader(key: String, string: String): RuntimeShader {
        // Cookies only requests this effect on supported devices. Guard the actual creation too.
        if (isRuntimeShaderSupported()) return runtimeShaders.getOrPut(key) { RuntimeShader(string) }
        error("Runtime shaders require Android 13 or later")
    }

    fun clear() {
        runtimeShaders.clear()
    }
}
