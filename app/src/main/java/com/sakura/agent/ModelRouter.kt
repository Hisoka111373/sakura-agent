package com.sakura.agent

/** Decides when the small local model is not enough and a stronger (online) model should take over. */
object ModelRouter {
    private val cues = Regex("""\b(?:codigo|programa|programar|funcion|script|python|kotlin|java|javascript|html|css|sql|error|bug|algoritmo|regex|""" +
        """explica(?:me)? (?:detalladamente|a fondo|paso a paso)|paso a paso|analiza|compara|traduce|traduceme|resume|resumeme|redacta|ensayo|""" +
        """demuestra|ecuacion|integral|derivada|probabilidad|estrategia|plan de negocio|diferencia entre|ventajas y desventajas)\b""")

    fun needsStrongModel(text: String): Boolean {
        if (text.length > 350 || text.contains("```")) return true
        if (text.count { it == ';' || it == '{' } >= 2) return true
        return cues.containsMatchIn(Skills.normalized(text))
    }

    private val imageVerb = Regex("""\b(?:genera|generame|crea|creame|dibuja|dibujame|haz|hazme|pinta|pintame|disena|disename|imagina)\b""")
    private val imageNoun = Regex("""\b(?:imagen|imagenes|foto|fotografia|dibujo|ilustracion|retrato|wallpaper|fondo de pantalla|logo|poster|arte|avatar|paisaje)\b""")
    private val imageLead = Regex("""\b(?:genera|generame|crea|creame|dibuja|dibujame|haz|hazme|pinta|pintame|disena|disename|imagina)\s+(?:(?:una?|el|la|unas?|unos)\s+)?(?:(?:imagen|imagenes|foto|fotografia|dibujo|ilustracion|retrato|wallpaper|fondo de pantalla|logo|poster|arte|avatar)\s+)?(?:(?:de|del|con|sobre|que muestre|donde salga)\s+)?""")

    /** Returns the picture description when the message asks for an image, else null. */
    fun imagePrompt(original: String): String? {
        val text = Skills.normalized(original)
        if (text.length > 700) return null
        val drawLike = Regex("""^\W*(?:dibuja|dibujame|pinta|pintame|imagina)\b""").containsMatchIn(text)
        if (!(drawLike || (imageVerb.containsMatchIn(text) && imageNoun.containsMatchIn(text)))) return null
        val lead = imageLead.find(text) ?: return null
        val start = lead.range.last + 1
        val prompt = original.substring(minOf(start, original.length)).trim()
        return prompt.takeIf { it.length >= 3 }
    }
}
