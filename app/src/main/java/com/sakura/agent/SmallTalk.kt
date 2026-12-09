package com.sakura.agent

/** Instant canned replies for greetings, thanks and "what can you do" so they never wait for the model. */
object SmallTalk {
    private val greeting = Regex("""(?:hola|holi|buenas|hey|hello|buenos dias|buenas tardes|buenas noches|que onda|ola)(?: sakura)?[!.¿? ]*""")
    private val thanks = Regex("""(?:muchas )?(?:gracias|thanks|thank you|mil gracias|te lo agradezco)(?: sakura)?[!. ]*""")
    private val bye = Regex("""(?:adios|chao|chau|hasta luego|nos vemos|bye|hasta manana)(?: sakura)?[!. ]*""")
    private val how = Regex("""(?:como estas|que tal|como te va|como andas|como te sientes)(?: sakura)?[!¿? ]*""")
    private val who = Regex("""(?:quien eres|como te llamas|que eres|presentate)[!¿? ]*""")
    private val abilities = Regex("""(?:que puedes hacer|que sabes hacer|ayuda|help|que haces|para que sirves|comandos|ejemplos)[!¿? ]*""")

    private fun pick(options: List<String>, seed: Long) = options[Math.floorMod(seed, options.size.toLong()).toInt()]

    fun reply(input: String, seed: Long = System.currentTimeMillis() / 1000): String? {
        if (input.length > 60) return null
        val t = Skills.normalized(input.trim()).trimStart('¿', '¡', ' ')
        return when {
            greeting.matches(t) -> pick(listOf("¡Hola! ¿Qué hacemos florecer hoy?", "¡Hola! Aquí estoy. ¿Qué necesitas?", "¡Qué gusto verte! Cuéntame."), seed)
            thanks.matches(t) -> pick(listOf("¡De nada! Aquí sigo para lo que necesites.", "¡Con gusto! ¿Seguimos?"), seed)
            bye.matches(t) -> pick(listOf("¡Hasta luego! Aquí estaré cuando me llames.", "¡Nos vemos! Que tengas un lindo día."), seed)
            how.matches(t) -> pick(listOf("¡Muy bien, lista para ayudarte! ¿Y tú?", "Contenta y con ganas de hacer cosas contigo. ¿Qué hacemos?"), seed)
            who.matches(t) -> "Soy Sakura, tu agente de IA. Converso con un modelo que corre en tu teléfono y, cuando hace falta, puedo usar herramientas: buscar en la web, abrir apps y APK, crear imágenes, calcular y programar temporizadores."
            abilities.matches(t) -> capabilities
            else -> null
        }
    }

    val capabilities = "Esto puedo hacer:\n" +
        "• Buscar: «busca recetas de ramen» (con resumen y fuentes).\n" +
        "• Clima y noticias: «clima en Bogotá», «noticias de tecnología», «resumen de mi día».\n" +
        "• Contactos y agenda: «llama a mamá», «escríbele a Juan que llego tarde», «qué tengo mañana», «agenda dentista el viernes a las 3».\n" +
        "• Voz: activa el modo manos libres en los ajustes del chat.\n" +
        "• Apps: «abre WhatsApp», «abre YouTube y busca lofi», «abre un apk».\n" +
        "• Imágenes: «dibuja un gato astronauta».\n" +
        "• Teléfono: «temporizador de 10 minutos», «alarma a las 7:30», «llévame a Plaza de Bolívar», «ajustes de wifi».\n" +
        "• Recordatorios: «recuérdame en 10 minutos tomar agua», «recuérdame a las 5 pm llamar a mamá», «mis recordatorios» (salen como notificación).\n" +
        "• Listas: «agrega leche a mi lista de compras», «mi lista de compras», «quita leche de mi lista».\n" +
        "• Resumen diario: «resumen diario a las 7 am» (notificación; «quita el resumen diario» para cancelar).\n" +
        "• Música y videos libres: «descarga música relajante», «descárgame un video de gatos» (licencias abiertas, se guardan en Music/Sakura o Movies/Sakura).\n" +
        "• Por voz: di «Sakura, …» con el modo manos libres.\n" +
        "• Al instante: «cuánto es 12 por 8», «10 km a millas», «qué hora es», «lanza un dado», «cara o cruz», «cuántos días faltan para navidad», «qué día cae el 5 de marzo de 2027», «elige entre pizza o tacos», «genera una contraseña de 16 caracteres».\n" +
        "• Consultas difíciles: si configuras un modelo en línea, lo uso solo para esas."
}
