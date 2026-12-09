package com.sakura.agent

/** Turns the measured speed into a plain recommendation about which local model to use. */
object ModelAdvisor {
    fun advice(tokensPerSecond: Double): String = when {
        tokensPerSecond >= 14.0 -> "Tu teléfono va sobrado: puedes probar Qwen2.5 1.5B desde Descargas (responde mejor, ~3 veces más lento). El 0.5B sigue siendo el más rápido."
        tokensPerSecond >= 6.0 -> "Velocidad buena para el 0.5B. El 1.5B sería unas 3 veces más lento: úsalo solo si prefieres calidad a rapidez."
        else -> "Va lento: mantén el 0.5B con esfuerzo Bajo y cierra otras apps. Para preguntas difíciles configura un modelo en línea y Sakura lo usará sola."
    }
}
