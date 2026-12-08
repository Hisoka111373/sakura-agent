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
