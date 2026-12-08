package com.sakura.agent

/**
 * Deterministic local replies used only when no GGUF and no cloud provider are active.
 * They are not model output and never pretend to be AI-generated. The goal is that the
 * chat always answers, even before the first model download.
 */
object QuickReplyPolicy {
    private val greeting = Regex("^(hola|buenas|hey|hello|buenos dias|buenas tardes|buenas noches)[!.? ]*$")
    private val thanks = Regex("^(gracias|thanks|thank you)[!. ]*$")
    private val helpCue = Regex("(ayuda|que puedes hacer|comandos|ejemplos|opciones|capacidades|como funcionas|quien eres)")

    fun searchNeedsInternet(query: String): String =
        "Para buscar «${query.take(120)}» en la web necesito que autorices Internet en Privacidad. " +
            "La búsqueda se hace con Wikipedia/DuckDuckGo Lite (o Brave si guardaste la clave) y los resultados se muestran como texto no confiable."

    fun reply(input: String, internetAllowed: Boolean): String {
        val text = Skills.normalized(input.trim().take(400))
        return when {
            greeting.matches(text) -> "¡Hola! Soy Sakura. Ahora no hay un modelo GGUF cargado, así que no puedo redactar con IA todavía. " +
                "Pero ya puedo hacer cosas reales: dime «busca recetas de ramen», «abre WhatsApp» o «abre YouTube y busca lofi». " +
                "Cada acción usa red o abre una app con tu confirmación."
            helpCue.containsMatchIn(text) -> help(internetAllowed)
            thanks.matches(text) -> "¡De nada! Cuando quieras, descarga el GGUF 0.5B en Modelos para conversar con IA o pídeme una búsqueda o abrir una app."
            else -> "No hay un modelo GGUF cargado, así que no voy a inventar una respuesta de IA. " +
                "Sí puedo ayudarte ya con acciones locales: «busca …» en la web, «abre WhatsApp», «abre YouTube y busca …», " +
                "«lee README.md de usuario/repo», «descarga whisper tiny» o «dibuja un gato». " +
                "Para conversación libre, descarga Qwen2.5 0.5B (~491 MB) desde Modelos." +
                if (internetAllowed) "" else " Activa Internet en Privacidad para las búsquedas y GitHub."
        }
    }

    private fun help(internetAllowed: Boolean): String = buildString {
        append("Puedo responder sin modelo, de forma determinista (no es IA generativa):\n")
        append("• «busca documentación de Kotlin» → resultados web en el chat.\n")
        append("• «abre WhatsApp» o «abre Ajustes» → resuelve el nombre visible de la app instalada.\n")
        append("• «abre YouTube y busca lofi» → abre la app con la búsqueda.\n")
        append("• «lee README.md de usuario/repo» y «recuerda …» → GitHub y notas privadas.\n")
        append("• «dibuja un gato astronauta» → imagen por Internet; «cuánto es 12 por 8», «qué hora es» → al instante.\n")
        append("Con un GGUF cargado o un proveedor en línea también puedo conversar y resumir.\n")
        append(if (internetAllowed) "Internet está autorizado en Sakura." else "Autoriza Internet en Privacidad para buscar, GitHub y descargas.")
    }
}
