package com.sakura.agent

/** Pure rules (JVM-testable) that turn Sakura's mood and the text itself into TTS pitch/rate. */
object VoiceMood {
    data class Profile(val pitch: Float, val rate: Float)

    fun profile(event: String, text: String, kawaii: Boolean): Profile {
        var pitch = if (kawaii) 1.2f else 1.0f
        var rate = if (kawaii) 1.05f else 1.0f
        when (event) {
            "Celebrar" -> { pitch += .10f; rate += .08f }
            "Saltito" -> { pitch += .08f; rate += .06f }
            "Saludo" -> { pitch += .04f; rate += .02f }
            "Corazón" -> { pitch += .05f; rate -= .06f }
            "Lista" -> { pitch += .03f }
            "Pensando" -> { pitch -= .05f; rate -= .08f }
            "Pausa" -> { pitch -= .05f; rate -= .10f }
            "Error" -> { pitch -= .10f; rate -= .10f }
            "Dormir" -> { pitch -= .12f; rate -= .25f }
            "Buscando", "Leyendo" -> { rate -= .02f }
        }
        val t = text.take(400)
        if (t.contains('?') || t.contains('¿')) pitch += .04f
        if (t.count { it == '!' || it == '¡' } >= 2) { pitch += .05f; rate += .04f }
        if (t.length > 300) rate -= .03f
        return Profile(pitch.coerceIn(.7f, 1.5f), rate.coerceIn(.7f, 1.4f))
    }
}
