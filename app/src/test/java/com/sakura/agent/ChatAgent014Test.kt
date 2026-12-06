package com.sakura.agent

import org.junit.Assert.*
import org.junit.Test

class ChatAgent014Test {
    private val apps = listOf(
        InstalledApp("WhatsApp", "com.whatsapp"),
        InstalledApp("Ajustes", "com.android.settings"),
        InstalledApp("Cámara", "com.android.camera"),
        InstalledApp("YouTube", "com.google.android.youtube"),
        InstalledApp("Chrome", "com.android.chrome"),
        InstalledApp("WhatsApp Business", "com.whatsapp.w4b")
    )

    @Test fun resolvesInstalledAppsByVisibleName() {
        assertEquals("com.whatsapp", AppQuery.best("whatsapp", apps)?.packageName)
        assertEquals("com.whatsapp", AppQuery.best("WhatsApp", apps)?.packageName)
        assertEquals("com.android.settings", AppQuery.best("ajustes", apps)?.packageName)
        assertEquals("com.android.camera", AppQuery.best("la cámara", apps)?.packageName)
        assertEquals("com.google.android.youtube", AppQuery.best("youtube", apps)?.packageName)
        assertEquals("com.android.chrome", AppQuery.best("navegador", apps)?.packageName)
        assertEquals("com.whatsapp.w4b", AppQuery.best("whatsapp business", apps)?.packageName)
        assertNull(AppQuery.best("app que no existe", apps))
    }

    @Test fun chatRouterOpensDynamicAppsAndChainsSearch() {
        assertEquals("WhatsApp", (ChatRouter.detect("abre WhatsApp") as ChatAction.OpenAppQuery).name)
        assertEquals("calculadora", (ChatRouter.detect("abre la calculadora.") as ChatAction.OpenAppQuery).name)
        assertEquals("ajustes", (ChatRouter.detect("abre ajustes") as ChatAction.OpenAppQuery).name)
        assertTrue(ChatRouter.detect("abre youtube") is ChatAction.OpenApp)

        val chained = ChatRouter.detect("abre YouTube y busca lofi") as ChatAction.OpenAndSearch
        assertEquals("YouTube", chained.app)
        assertEquals("lofi", chained.query)
        assertEquals("YouTube", chained.kind)

        val browser = ChatRouter.detect("abre el navegador y busca kotlin") as ChatAction.OpenAndSearch
        assertEquals("navegador", browser.app)
        assertEquals("kotlin", browser.query)
        assertEquals("Google", browser.kind)
    }

    @Test fun searchQueriesLoseCommandWordsBeforeRouting() {
        val search = ChatRouter.detect("busca en youtube lofi") as ChatAction.Search
        assertEquals("lofi", search.query)
        assertTrue(search.video)
        assertEquals("recetas", (ChatRouter.detect("busca recetas en la web") as ChatAction.Search).query)
    }

    @Test fun quickRepliesAlwaysAnswerWithoutAModel() {
        val greeting = QuickReplyPolicy.reply("hola", false)
        assertTrue(greeting.contains("modelo"))
        assertTrue(greeting.contains("busca"))
        assertTrue(greeting.contains("abre"))

        val help = QuickReplyPolicy.reply("¿qué puedes hacer?", false)
        assertTrue(help.contains("no es IA"))
        assertTrue(help.contains("Privacidad"))

        val generic = QuickReplyPolicy.reply("explícame Kotlin", true)
        assertTrue(generic.contains("No hay un modelo"))
        assertTrue(generic.contains("abre"))

        assertTrue(QuickReplyPolicy.searchNeedsInternet("kotlin").contains("Internet"))
    }

    @Test fun newActionsAreReviewedNotAutoApproved() {
        assertEquals(AutopilotPolicy.Risk.MEDIUM, AutopilotPolicy.risk("open_app_named"))
        assertEquals(AutopilotPolicy.Risk.MEDIUM, AutopilotPolicy.risk("open_app_query"))
        assertEquals(AutopilotPolicy.Risk.MEDIUM, AutopilotPolicy.risk("open_and_search"))
        assertFalse(AutopilotPolicy.autoApprove(true, "open_and_search"))
        assertEquals(AutopilotPolicy.Risk.MEDIUM, AutopilotPolicy.risk("web_search"))
        assertFalse(AutopilotPolicy.autoApprove(true, "web_search"))
    }
}
