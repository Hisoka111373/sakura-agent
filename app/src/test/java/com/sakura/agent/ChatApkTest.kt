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
