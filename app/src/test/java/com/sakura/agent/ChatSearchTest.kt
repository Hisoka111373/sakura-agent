package com.sakura.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatSearchTest {
    @Test fun detectsSpanishAndEnglishSearchRequests() {
        assertTrue(Skills.isSearchRequest("busca una canción de Maná"))
        assertTrue(Skills.isSearchRequest("Búscame recetas de ramen"))
        assertTrue(Skills.isSearchRequest("buscar noticias de anime"))
        assertTrue(Skills.isSearchRequest("encuentra la documentación de Compose"))
        assertTrue(Skills.isSearchRequest("search Kotlin coroutines"))
        assertTrue(Skills.isSearchRequest("investiga sobre llama.cpp"))
    }

    @Test fun doesNotTreatNormalChatAsSearch() {
        assertFalse(Skills.isSearchRequest("explícame Kotlin Flow"))
        assertFalse(Skills.isSearchRequest("resume este texto"))
        assertFalse(Skills.isSearchRequest("buscaremos una solución juntos"))
        assertFalse(Skills.isSearchRequest("a".repeat(501)))
    }

    @Test fun stripsSearchPrefixAndRoutesKinds() {
        val video = Skills.task("Busca una canción de Maná")
        assertEquals("YouTube", video.kind)
        assertEquals("una canción de Maná", video.query)

        val web = Skills.task("busca documentación de Kotlin")
        assertEquals("Web", web.kind)
        assertEquals("documentación de Kotlin", web.query)
    }

    @Test fun formatsSearchResultsWithoutInventingLinks() {
        val empty = Skills.searchSummary("nada", emptyList())
        assertTrue(empty.contains("no devolvió resultados"))

        val summary = Skills.searchSummary("kotlin", listOf(
            SearchResult("Kotlin Docs", "https://kotlinlang.org/docs/", "Documentación oficial"),
            SearchResult("Compose", "https://developer.android.com/jetpack/compose", "")
        ))
        assertTrue(summary.contains("1. Kotlin Docs"))
        assertTrue(summary.contains("https://kotlinlang.org/docs/"))
        assertTrue(summary.contains("2. Compose"))
        assertTrue(summary.contains("No abrí ni descargué"))
    }

    @Test fun starterModelIsPinnedAndRecognized() {
        assertEquals(491_400_032L, StarterModel.entry.bytes)
        assertEquals("74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db", StarterModel.entry.sha256)
        assertTrue(StarterModel.matches("uuid_qwen2.5-0.5b-instruct-q4_k_m.gguf"))
        assertFalse(StarterModel.matches("qwen2.5-1.5b-instruct-q4_k_m.gguf"))
        assertTrue(StarterModel.matchesFast("Qwen2.5-Coder-0.5B-Instruct.Q4_K_M.gguf"))
    }

    @Test fun cleanQueryStripsCommandsAndDestinations() {
        assertEquals("recetas de ramen", Skills.cleanQuery("busca recetas de ramen"))
        assertEquals("lofi", Skills.cleanQuery("busca en youtube lofi"))
        assertEquals("kotlin", Skills.cleanQuery("busca kotlin en la web"))
        assertEquals("una canción de Maná", Skills.cleanQuery("Busca una canción de Maná"))
    }

    @Test fun providersHaveEditableModelSuggestions() {
        TextProtocol.providers.filter { it != "Local" }.forEach { provider ->
            assertTrue("Falta sugerencia para $provider", TextProtocol.suggestions[provider].orEmpty().isNotEmpty())
            assertTrue(TextProtocol.firstModel(provider).isNotBlank())
        }
        assertEquals("openai_key", TextConfig("OpenAI", "gpt-4o-mini").key)
        assertTrue(NetworkPolicy.credentialKeys.contains("brave_key"))
    }
}
