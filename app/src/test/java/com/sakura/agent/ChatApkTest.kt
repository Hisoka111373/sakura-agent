package com.sakura.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatApkTest {
    @Test fun detectsApkRequests() {
        assertEquals(ChatAction.OpenApk, ChatRouter.detect("abre un apk"))
        assertEquals(ChatAction.OpenApk, ChatRouter.detect("Quiero instalar un archivo APK"))
        assertEquals(ChatAction.OpenApk, ChatRouter.detect("instala el apk"))
    }

    @Test fun apkDoesNotBreakAppOpening() {
        assertTrue(ChatRouter.detect("abre WhatsApp") is ChatAction.OpenAppQuery || ChatRouter.detect("abre WhatsApp") is ChatAction.OpenApp)
    }
}

class ChatApkVariantsTest {
    @Test fun feminineAndLooseForms() {
        assertEquals(ChatAction.OpenApk, ChatRouter.detect("abre la apk"))
        assertEquals(ChatAction.OpenApk, ChatRouter.detect("abre el apk de minecraft"))
        assertEquals(ChatAction.OpenApk, ChatRouter.detect("quiero instalar un apk"))
    }
}

class VoiceMoodTest {
    @Test fun moodChangesPitch() {
        val calm = VoiceMood.profile("Saludo", "hola", true)
        val sleepy = VoiceMood.profile("Dormir", "hola", true)
        assertTrue(sleepy.pitch < calm.pitch && sleepy.rate < calm.rate)
    }
}

class ToolIntentTest {
    @Test fun parsesProposals() {
        assertEquals(ChatAction.Search("clima de Bogotá"), ToolIntent.parse("{\"tool\":\"buscar\",\"arg\":\"clima de Bogotá\"}"))
        assertEquals(ChatAction.OpenApk, ToolIntent.parse("claro: {\"tool\":\"abrir_apk\",\"arg\":\"\"}"))
        assertEquals(null, ToolIntent.parse("{\"tool\":\"borrar\",\"arg\":\"todo\"}"))
        assertEquals(null, ToolIntent.parse("sin json"))
    }
    @Test fun gateIsNarrow() {
        assertTrue(ToolIntent.looksActionable("ponme música para estudiar"))
        assertTrue(!ToolIntent.looksActionable("cuéntame un chiste"))
    }
}

class LocalToolsTest {
    private val now = java.time.ZonedDateTime.of(2026, 12, 8, 15, 30, 0, 0, java.time.ZoneId.of("America/Bogota"))
    @Test fun calculates() {
        assertTrue(LocalTools.answer("cuánto es 12 por 8", now)!!.endsWith("= 96"))
        assertTrue(LocalTools.answer("calcula (2+3)*4", now)!!.endsWith("= 20"))
        assertTrue(LocalTools.answer("15% de 200", now)!!.contains("30"))
        assertEquals(null, LocalTools.answer("hola cómo estás", now))
        assertEquals(null, LocalTools.answer("2024", now))
    }
    @Test fun converts() {
        assertTrue(LocalTools.answer("convierte 10 km a millas", now)!!.contains("6.21371"))
        assertTrue(LocalTools.answer("100 c a f", now)!!.contains("212"))
    }
    @Test fun dateAndTime() {
        assertTrue(LocalTools.answer("qué hora es", now)!!.startsWith("Son las"))
        assertTrue(LocalTools.answer("qué día es hoy", now)!!.contains("2026"))
    }
}

class DeviceIntentsTest {
    @Test fun parsesPhoneActions() {
        assertEquals(ChatAction.Device("timer", "600"), DeviceIntents.parse("ponme un temporizador de 10 minutos"))
        assertEquals(ChatAction.Device("alarm", "07:30"), DeviceIntents.parse("pon una alarma para las 7:30 am"))
        assertEquals(ChatAction.Device("alarm", "19:00"), DeviceIntents.parse("ponme una alarma a las 7 de la tarde"))
        assertEquals(ChatAction.Device("maps", "plaza de bolivar"), DeviceIntents.parse("llevame a plaza de bolivar"))
        assertEquals(ChatAction.Device("settings", "wifi"), DeviceIntents.parse("abre los ajustes de wifi"))
        assertEquals(ChatAction.Device("call", "3001234567"), DeviceIntents.parse("llama al 300 123 4567"))
        assertEquals(null, DeviceIntents.parse("hola"))
    }
}

class ModelRouterTest {
    @Test fun detectsImageRequests() {
        assertEquals("gato astronauta", ModelRouter.imagePrompt("dibuja un gato astronauta"))
        assertEquals("un gato", ModelRouter.imagePrompt("genera una imagen de un gato"))
        assertEquals("un dragon en la luna", ModelRouter.imagePrompt("Hazme una foto de un dragon en la luna"))
        assertEquals(null, ModelRouter.imagePrompt("haz un resumen del libro"))
        assertEquals(null, ModelRouter.imagePrompt("hola"))
        assertEquals(ChatAction.Image("gato astronauta"), ChatRouter.detect("dibuja un gato astronauta"))
    }
    @Test fun escalatesHardRequests() {
        assertTrue(ModelRouter.needsStrongModel("escribe una función en python que ordene una lista"))
        assertTrue(!ModelRouter.needsStrongModel("hola cómo estás"))
    }
    @Test fun pollinationsUrlIsEncoded() {
        val url = ImageGen.pollinationsUrl("un gato", 7)
        assertTrue(url.startsWith("https://image.pollinations.ai/prompt/un%20gato") && url.endsWith("seed=7"))
    }
}

class WeatherSmallTalkTest {
    @Test fun parsesCity() {
        assertEquals("Bogotá", Weather.city("clima en Bogotá"))
        assertEquals("Medellín", Weather.city("¿Qué tiempo hace hoy en Medellín?"))
        assertEquals(null, Weather.city("hola"))
        assertEquals(ChatAction.WeatherAt("Cali"), ChatRouter.detect("clima en Cali"))
    }
    @Test fun weatherCodes() { assertEquals("despejado", Weather.codeText(0)); assertEquals("con tormenta", Weather.codeText(95)) }
    @Test fun smallTalkIsInstant() {
        assertTrue(SmallTalk.reply("hola", 1) != null)
        assertTrue(SmallTalk.reply("gracias!", 0) != null)
        assertTrue(SmallTalk.reply("¿qué puedes hacer?", 0)!!.contains("Esto puedo hacer"))
        assertEquals(null, SmallTalk.reply("explícame la fotosíntesis", 0))
    }
    @Test fun chanceTools() {
        assertTrue(LocalTools.answer("lanza un dado")!!.startsWith("Salió"))
        assertTrue(LocalTools.answer("cara o cruz")!!.startsWith("Salió"))
    }
}

class BatchATest {
    @Test fun learnsFacts() {
        assertEquals(listOf("Se llama Ana"), MemoryLearner.extract("Me llamo Ana"))
        assertTrue(MemoryLearner.extract("vivo en Cali, Colombia").contains("Vive en Cali"))
        assertTrue(MemoryLearner.extract("¿vivo en Cali?").isEmpty())
        assertTrue(!MemoryLearner.isNew("Vive en Cali", listOf(Memory("1", "Preferencia", "Vive en Cali"))))
    }
    @Test fun markdownBlocks() {
        assertEquals("• hola", MarkdownLite.lineText("- hola"))
        assertEquals("Título", MarkdownLite.lineText("## Título"))
    }
    @Test fun styleAndOrientation() {
        assertTrue(ModelRouter.styleHints("un gato en acuarela").contains("watercolor"))
        assertEquals("portrait", ModelRouter.orientation("dibuja un castillo vertical"))
        assertEquals("landscape", ModelRouter.orientation("un paisaje horizontal"))
        assertEquals(ChatAction.ImageAgain, ChatRouter.detect("otra variación"))
        assertEquals(ChatAction.Image("castillo vertical", "portrait"), ChatRouter.detect("dibuja un castillo vertical"))
    }
}

class PhoneAssistantTest {
    private val now = java.time.ZonedDateTime.of(2026, 12, 8, 10, 0, 0, 0, java.time.ZoneId.of("America/Bogota"))
    @Test fun parsesContactsAndMessages() {
        assertEquals(ChatAction.CallContact("mamá"), ChatRouter.detect("llama a mamá"))
        assertEquals(ChatAction.MessageTo("Juan", "llego tarde", "sms"), ChatRouter.detect("escríbele a Juan que llego tarde"))
        assertEquals(ChatAction.MessageTo("Ana", "ya voy", "whatsapp"), ChatRouter.detect("mándale a Ana por whatsapp que ya voy").let { it })
        assertEquals(null, PhoneAssistant.parse("escribe un poema que rime"))
    }
    @Test fun parsesAgendaNewsBriefing() {
        assertEquals(ChatAction.CalendarRead(1), PhoneAssistant.parse("qué tengo mañana"))
        assertEquals(null, PhoneAssistant.parse("qué tengo que hacer"))
        assertEquals(ChatAction.Briefing, PhoneAssistant.parse("dame el resumen de mi día"))
        assertEquals(ChatAction.News("tecnología"), PhoneAssistant.parse("noticias de tecnología"))
        assertEquals(ChatAction.News(""), PhoneAssistant.parse("noticias de hoy"))
    }
    @Test fun parsesDates() {
        val d = PhoneAssistant.whenOf("dentista el viernes a las 3 de la tarde", now)!!
        assertEquals(java.time.DayOfWeek.FRIDAY, d.dayOfWeek); assertEquals(15, d.hour)
        assertEquals(9, PhoneAssistant.whenOf("manana", now)!!.hour)
        assertEquals(null, PhoneAssistant.whenOf("comprar pan", now))
        assertEquals("Dentista", PhoneAssistant.titleOf("dentista el viernes a las 3 de la tarde"))
    }
    @Test fun newsTitles() {
        assertEquals(listOf("A & B - X"), NewsClient.titles("<item><title><![CDATA[A &amp; B - X]]></title></item>"))
    }
}

class ImageQuestionTest {
    @Test fun detectsQuestionsAboutPictures() {
        assertTrue(ModelRouter.asksAboutImage("¿Qué ves en esta foto?"))
        assertTrue(ModelRouter.asksAboutImage("describe la imagen"))
        assertTrue(!ModelRouter.asksAboutImage("hola"))
    }
}

class ImageSearchTest {
    @Test fun parsesPhotoAndBrowserRequests() {
        assertEquals(ChatAction.ImageSearch("recetas de pollo", false), ChatRouter.detect("busca fotos de recetas de pollo"))
        assertEquals(ChatAction.ImageSearch("recetas de pollo", true), ChatRouter.detect("busca fotos de recetas de pollo en el navegador"))
        assertEquals(ChatAction.BrowserSearch("recetas de pollo"), ChatRouter.detect("busca recetas de pollo en el navegador"))
        assertEquals(null, ImageSearch.parse("hola"))
    }
}

class QuickExtrasTest {
    private val now = java.time.ZonedDateTime.of(2026, 12, 8, 12, 0, 0, 0, java.time.ZoneId.of("America/Bogota"))
    @Test fun countdownAndWeekday() {
        assertEquals("Faltan 17 días para navidad (unas 2 semanas).", LocalTools.answer("¿Cuántos días faltan para navidad?", now))
        assertTrue(LocalTools.answer("qué día cae el 5 de marzo de 2027", now)!!.contains("viernes"))
    }
    @Test fun choiceAndPassword() {
        assertTrue(LocalTools.answer("elige entre pizza o tacos", now)!!.startsWith("Me quedo con:"))
        val pass = LocalTools.answer("genera una contraseña de 20 caracteres", now)!!.lineSequence().first().removePrefix("Contraseña: ")
        assertEquals(20, pass.length)
    }
    @Test fun ageFromBirthDate() {
        assertTrue(LocalTools.answer("naci el 8 de diciembre de 2000", now)!!.startsWith("Son 26 años"))
    }
}

class RemindersMediaTest {
    private val now = java.time.ZonedDateTime.of(2026, 12, 9, 14, 0, 0, 0, java.time.ZoneId.of("America/Bogota"))
    @Test fun remindersParse() {
        val a = Reminders.parse("Recuérdame en 10 minutos tomar agua", now) as ChatAction.Remind
        assertEquals("tomar agua", a.text)
        assertEquals(now.toInstant().toEpochMilli() + 600_000L, a.at)
        val b = Reminders.parse("recuérdame a las 5 pm llamar a mamá", now) as ChatAction.Remind
        assertEquals("llamar a mamá", b.text)
        assertEquals(17, java.time.ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(b.at), now.zone).hour)
        val c = Reminders.parse("recuérdame mañana a las 8 am pagar la luz", now) as ChatAction.Remind
        assertEquals(10, java.time.ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(c.at), now.zone).dayOfMonth)
        assertEquals(ChatAction.RemindList(false), Reminders.parse("mis recordatorios", now))
        assertEquals(ChatAction.RemindList(true), Reminders.parse("borra mis recordatorios", now))
    }
    @Test fun mediaParse() {
        assertEquals(ChatAction.MediaFetch("audio", "piano relajante"), MediaSearch.parse("busca música de piano relajante"))
        assertEquals(ChatAction.MediaFetch("video", "gatos"), MediaSearch.parse("descárgame un video de gatos"))
        assertEquals(null, MediaSearch.parse("busca videos de gatos"))
    }
    @Test fun wakeWord() {
        assertEquals("qué hora es", WakeWord.strip("Oye Sakura, qué hora es"))
        assertEquals("hola", WakeWord.strip("hola"))
    }
}

class ListsBriefThermalTest {
    @Test fun listsParse() {
        assertEquals(ChatAction.ListOp("add", "compras", "leche"), Lists.parse("agrega leche a mi lista de compras"))
        assertEquals(ChatAction.ListOp("add", "general", "pan integral"), Lists.parse("añade pan integral a mi lista"))
        assertEquals(ChatAction.ListOp("remove", "compras", "leche"), Lists.parse("quita leche de mi lista de compras"))
        assertEquals(ChatAction.ListOp("show", "compras", ""), Lists.parse("mi lista de compras"))
        assertEquals(ChatAction.ListOp("clear", "general", ""), Lists.parse("borra mi lista"))
        assertEquals(null, Lists.parse("hola"))
    }
    @Test fun dailyBriefParse() {
        assertEquals(ChatAction.DailyBrief(7, 30), DailyBrief.parse("dame un resumen diario a las 7:30 am"))
        assertEquals(ChatAction.DailyBrief(19, 0), DailyBrief.parse("resumen diario a las 7 pm"))
        assertEquals(ChatAction.DailyBrief(-1, 0), DailyBrief.parse("quita el resumen diario"))
        assertEquals(null, DailyBrief.parse("qué hora es"))
    }
    @Test fun thermalScalesTokens() {
        assertEquals(384, Thermal.tokens(384, Thermal.scaleFor(0)))
        assertEquals(192, Thermal.tokens(384, Thermal.scaleFor(3)))
        assertTrue(Thermal.tokens(100, Thermal.scaleFor(5)) >= 48)
    }
}

class ToolGrammarTest {
    @Test fun grammarListsOnlyKnownTools() {
        assertTrue(ToolIntent.grammar.startsWith("root ::="))
        for (tool in listOf("buscar", "video", "abrir_app", "abrir_apk", "fotos", "musica", "dibujar", "ninguna")) assertTrue(ToolIntent.grammar.contains("\"$tool\""))
    }
    @Test fun parsesNewToolsFromGrammarOutput() {
        assertEquals(ChatAction.ImageSearch("montañas", false), ToolIntent.parse("{\"tool\":\"fotos\",\"arg\":\"montañas\"}"))
        assertEquals(ChatAction.MediaFetch("audio", "jazz"), ToolIntent.parse("{\"tool\":\"musica\",\"arg\":\"jazz\"}"))
        assertEquals(null, ToolIntent.parse("{\"tool\":\"ninguna\",\"arg\":\"\"}"))
    }
}

class AudioResampleTest {
    @Test fun resamplesToSixteenKilohertz() {
        val input = FloatArray(48000) { 0.5f }
        val out = AudioDecoder.resample(input, input.size, 48000)
        assertEquals(16000, out.size)
        assertTrue(out.all { Math.abs(it - 0.5f) < 1e-5f })
        assertEquals(16000, AudioDecoder.resample(FloatArray(16000), 16000, 16000).size)
    }
}

class ToolIntentCommandTest {
    @Test fun commandToolReusesTheRouter() {
        assertEquals(ChatAction.ImageSearch("montañas", false), ToolIntent.parse("{\"tool\":\"comando\",\"arg\":\"busca fotos de montañas\"}"))
        assertTrue(ToolIntent.parse("{\"tool\":\"comando\",\"arg\":\"recuérdame en 10 minutos las llaves\"}") is ChatAction.Remind)
        assertEquals(ChatAction.ListOp("add", "compras", "huevos"), ToolIntent.parse("{\"tool\":\"comando\",\"arg\":\"agrega huevos a mi lista de compras\"}"))
        assertEquals(null, ToolIntent.parse("{\"tool\":\"comando\",\"arg\":\"hola\"}"))
        assertTrue(ToolIntent.looksActionable("no me dejes olvidar las llaves"))
    }
    @Test fun choiceNeedsExplicitCue() {
        assertEquals(null, LocalTools.answer("decide si debo comprar una casa o alquilar"))
    }
}
