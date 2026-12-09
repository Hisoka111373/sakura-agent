package com.sakura.agent

/** Turns the measured speed into a plain recommendation about which local model to use. */
object ModelAdvisor {
    /** For phones with 8 GB of RAM or more the catalog offers a clearly smarter main model. */
    const val bigModelHint = "Con 8 GB de RAM o más puedes descargar «Qwen3 4B Instruct 2507» (≈2.5 GB) desde Descargas: es el más capaz de la lista, aunque más lento que el 0.5B."

    fun advice(tokensPerSecond: Double): String = base(tokensPerSecond) + if (tokensPerSecond >= 6.0) "\n$bigModelHint" else ""

    private fun base(tokensPerSecond: Double): String = when {
        tokensPerSecond >= 14.0 -> "Tu teléfono va sobrado: puedes probar Qwen2.5 1.5B desde Descargas (responde mejor, ~3 veces más lento). El 0.5B sigue siendo el más rápido."
        tokensPerSecond >= 6.0 -> "Velocidad buena para el 0.5B. El 1.5B sería unas 3 veces más lento: úsalo solo si prefieres calidad a rapidez."
        else -> "Va lento: mantén el 0.5B con esfuerzo Bajo y cierra otras apps. Para preguntas difíciles configura un modelo en línea y Sakura lo usará sola."
    }
}
