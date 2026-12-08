package com.sakura.agent

/** Extracts durable personal facts from a plain statement; never from questions or commands. */
object MemoryLearner {
    private val tail = """([^,.;!?\n]{2,45})"""
    private val rules: List<Pair<Regex, (String) -> String>> = listOf(
        Regex("""\b(?:me llamo|mi nombre es|puedes llamarme)\s+([A-Za-zÁÉÍÓÚÑáéíóúñ]{2,20})""", RegexOption.IGNORE_CASE) to { v -> "Se llama $v" },
        Regex("""\bvivo en $tail""", RegexOption.IGNORE_CASE) to { v -> "Vive en $v" },
        Regex("""\bsoy de $tail""", RegexOption.IGNORE_CASE) to { v -> "Es de $v" },
        Regex("""\bme gusta(?:n)? (?:mucho )?$tail""", RegexOption.IGNORE_CASE) to { v -> "Le gusta $v" },
        Regex("""\btrabajo (?:en|como|de) $tail""", RegexOption.IGNORE_CASE) to { v -> "Trabaja en/como $v" },
        Regex("""\bestoy (?:aprendiendo|estudiando) $tail""", RegexOption.IGNORE_CASE) to { v -> "Está aprendiendo $v" },
        Regex("""\bmi cumplea(?:ñ|n)os es (?:el )?$tail""", RegexOption.IGNORE_CASE) to { v -> "Cumpleaños: $v" },
    )

    fun extract(text: String): List<String> {
        val t = text.trim()
        if (t.length > 300 || t.contains('?') || t.contains('¿') || t.contains('\n')) return emptyList()
        return rules.mapNotNull { (regex, build) ->
            regex.find(t)?.groupValues?.get(1)?.trim()?.takeIf { it.length >= 2 }?.let(build)
        }.distinct().take(2)
    }

    fun isNew(fact: String, existing: List<Memory>): Boolean =
        existing.none { it.text.equals(fact, ignoreCase = true) || it.text.contains(fact, ignoreCase = true) }
}
