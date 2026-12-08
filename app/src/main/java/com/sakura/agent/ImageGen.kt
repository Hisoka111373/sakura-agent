package com.sakura.agent

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.random.Random

/**
 * Image generation for the chat. Local checkpoints (Stable Diffusion, etc.) cannot run in Sakura because
 * the app has no diffusion engine, so images come from the network:
 *  1. fal.ai FLUX schnell when the user saved a fal key (best quality, paid by the user's plan);
 *  2. otherwise Pollinations' anonymous FLUX endpoint (free, no account; roughly one image per 15 s).
 * Only the text prompt leaves the phone.
 */
object ImageGen {
    private const val MAX_BYTES = 12 * 1024 * 1024
    private const val QUALITY = ", highly detailed, sharp focus, professional lighting, high quality, 4k"

    /** Cleans the user's words and adds quality hints that help FLUX-style models. */
    fun enhance(prompt: String): String {
        val clean = prompt.trim().trimEnd('.', '!', '?').replace(Regex("""\s+"""), " ").take(500)
        val style = ModelRouter.styleHints(clean).let { if (it.isBlank()) "" else ", $it" }
        return (if (clean.contains("detailed", true)) clean else clean + QUALITY) + style
    }

    fun pollinationsUrl(prompt: String, seed: Int = Random.nextInt(1, 1_000_000), orientation: String = "square"): String {
        val (w, h) = when (orientation) { "portrait" -> 832 to 1216; "landscape" -> 1216 to 832; else -> 1024 to 1024 }
        return "https://image.pollinations.ai/prompt/" + URLEncoder.encode(enhance(prompt), "UTF-8").replace("+", "%20") +
            "?width=$w&height=$h&model=flux&nologo=true&seed=$seed"
    }

    class Result(val file: File, val provider: String, val galleryNote: String)

    /** Blocking: call from Dispatchers.IO. */
    fun generate(context: Context, prompt: String, falKey: String, orientation: String = "square"): Result {
        require(NetworkPolicy.text(prompt, 600)) { "Describe la imagen en menos de 600 caracteres." }
        var failure: Exception? = null
        if (falKey.isNotBlank()) {
            try {
                val job = CloudClient.submit(falKey, "Imagen", enhance(prompt), orientation)
                repeat(45) {
                    val r = CloudClient.check(falKey, job)
                    if (r.urls.isNotEmpty()) return save(context, download(r.urls.first()), "fal.ai FLUX schnell")
                    Thread.sleep(2000)
                }
                error("fal.ai tardó demasiado.")
            } catch (e: Exception) { failure = e }
        }
        try {
            return save(context, download(pollinationsUrl(prompt, orientation = orientation)), if (failure == null) "Pollinations FLUX (gratis)" else "Pollinations FLUX (fal.ai falló)")
        } catch (e: Exception) {
            val cause = failure?.let { " fal.ai: ${it.message}." }.orEmpty()
            error("No pude generar la imagen: ${e.message}.$cause")
        }
    }

    private fun download(url: String): ByteArray {
        val uri = NetworkPolicy.https(url)
        val conn = URL(uri.toString()).openConnection() as HttpURLConnection
        conn.connectTimeout = 20_000; conn.readTimeout = 120_000
        conn.setRequestProperty("User-Agent", "SakuraAgent/0.16")
        try {
            val code = conn.responseCode
            if (code == 429) error("el servicio gratuito permite una imagen cada ~15 s; espera un momento y repite")
            if (code !in 200..299) error("el servicio respondió HTTP $code")
            val out = java.io.ByteArrayOutputStream()
            conn.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buffer); if (n < 0) break
                    out.write(buffer, 0, n)
                    if (out.size() > MAX_BYTES) error("imagen demasiado grande")
                }
            }
            val bytes = out.toByteArray()
            require(isImage(bytes)) { "la respuesta no era una imagen" }
            return bytes
        } finally { conn.disconnect() }
    }

    internal fun isImage(b: ByteArray): Boolean = b.size > 8 &&
        ((b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte()) ||
            (b[0] == 0x89.toByte() && b[1] == 0x50.toByte() && b[2] == 0x4E.toByte() && b[3] == 0x47.toByte()) ||
            (b[0] == 'R'.code.toByte() && b[1] == 'I'.code.toByte() && b[8] == 'W'.code.toByte()))

    private fun save(context: Context, bytes: ByteArray, provider: String): Result {
        val png = bytes[1] == 0x50.toByte()
        val ext = if (png) "png" else "jpg"
        val dir = File(context.filesDir, "images").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val file = File(dir, "sakura_$stamp.$ext")
        file.writeBytes(bytes)
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(30)?.forEach { it.delete() }
        val note = try {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "Sakura_$stamp.$ext")
                put(MediaStore.Images.Media.MIME_TYPE, if (png) "image/png" else "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Sakura")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) { context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }; "Guardada también en Galería › Sakura." }
            else "No pude copiarla a la Galería."
        } catch (_: Exception) { "No pude copiarla a la Galería." }
        return Result(file, provider, note)
    }
}
