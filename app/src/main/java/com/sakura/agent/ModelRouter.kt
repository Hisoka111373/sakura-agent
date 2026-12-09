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

    private val imageQuestion = Regex("""\b(?:que ves|que hay en|que aparece|que sale|describe|describeme|que es esto|que es eso|que dice|analiza esta|analiza esto|explica esta|explica esto|lee esta|traduce esto|traduce esta)\b""")
    /** True when the message is a question about an attached picture. */
    fun asksAboutImage(text: String): Boolean = imageQuestion.containsMatchIn(Skills.normalized(text))

    /** Style hints in English, picked from the user's own words. */
    fun styleHints(prompt: String): String {
        val t = Skills.normalized(prompt)
        val hints = listOfNotNull(
            "anime style, vibrant colors".takeIf { "anime" in t },
            "watercolor painting, soft washes".takeIf { "acuarela" in t },
            "photorealistic, natural light, 85mm lens".takeIf { Regex("""\b(?:realista|fotorrealista|fotografico)\b""").containsMatchIn(t) },
            "pixel art, 16-bit".takeIf { "pixel" in t },
            "3D render, soft lighting".takeIf { Regex("""\b3d\b""").containsMatchIn(t) },
            "oil painting, textured brush strokes".takeIf { "oleo" in t },
            "pencil sketch, graphite".takeIf { "boceto" in t || "lapiz" in t },
            "cyberpunk neon city lighting".takeIf { "cyberpunk" in t },
            "minimalist flat design, clean shapes".takeIf { "minimalista" in t })
        return hints.joinToString(", ")
    }

    /** portrait / landscape / square from words like «vertical» or «horizontal». */
    fun orientation(text: String): String {
        val t = Skills.normalized(text)
        return when {
            Regex("""\b(?:vertical|retrato|celular|portrait)\b""").containsMatchIn(t) -> "portrait"
            Regex("""\b(?:horizontal|panoramic[ao]|paisaje|landscape|wallpaper|fondo de pantalla)\b""").containsMatchIn(t) -> "landscape"
            else -> "square"
        }
    }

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
