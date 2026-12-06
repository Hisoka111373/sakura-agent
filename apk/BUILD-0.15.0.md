# Sakura 0.15.0 — compilación local verificada

Archivo: `SakuraAgent-0.15.0-arm64-debug.apk`.

- Commit base: `e6095db758045140cfdfa4315cd85cfd53836505` (`main`) + cambios locales sin commitear.
- Compilada localmente en Kali aarch64; no es un artefacto de GitHub Actions.
- Tamaño: 84277953 bytes
- SHA-256: `8dc611a39fe430c6bf044a10772928d0fcb5e9bfec412d28efdea3b0fe4989ce`
- Versión: `versionCode 17`, `versionName 0.15.0`
- NDK: `27.0.12077973`; CMake 3.31.6 (aviso CXX5304 por aliases); LLVM 18 nativo (wrapper aarch64).
- Comandos: `./gradlew :app:testDebugUnitTest` y `./gradlew :app:assembleDebug` en verde
  (Gradle Wrapper 8.9, AGP 8.7.3).
- Nativo incluido: `libsakura_llm.so`, `libllama.so`, `libggml*.so` para `arm64-v8a`.
- APK debug para ARM64/Android 13+. **No probada en un teléfono físico**; el rendimiento
  y la compatibilidad real siguen pendientes de medición.

Cambios principales sobre 0.14.0:

- Caché de prefijo KV en `sakura_llm.cpp`: reutiliza el contexto ya evaluado entre turnos,
  con fallback a limpieza completa si el backend no permite recortar el sufijo. Debe reducir
  la latencia del segundo mensaje en adelante y la sensación de «se quedó pensando».
- Una sola mascota: se eliminó la mascota superpuesta del héroe y la de la tarjeta del
  Jardín. La ilustración grande saluda con una pulsación y una burbuja de frase al abrir
  la página; tocarla reproduce el saludo.
- Chip de sugerencias en el chat vacío: buscar en la web, abrir una app y abrir+buscar.
- Se conserva la búsqueda web sin clave y la apertura de apps por nombre visible.

Las APK 0.12.0, 0.13.0 y 0.14.0 se borraron de `apk/` a petición del propietario.

Enviada a Telegram `@Apkscodebot` (chat `8180084512`). La compilación **final** se envió
en 3 partes por el límite de 50 MB del Bot API (reemplaza el envío previo de 2 partes):
parte 0 `BQACAgEAAxkDAAM2axUG8jX_XlmU3AABDdRWm8ljkwsOAAIkCwACTWKpROgdwTG1fiF6PQQ`,
parte 1 `BQACAgEAAxkDAAM3axUHAAG7i98CJbl1bTMVX4tPnOEjAAIlCwACTWKpRH6xvYLZyrwnPQQ`,
parte 2 `BQACAgEAAxkDAAM4axUHAuhdzCg4Zrpvr5QHJonoM1gAAiYLAAJNYqlEkL11p03hB-A9BA`.
Unir: `cat SakuraAgent-0.15.0-arm64-debug.apk.part0 SakuraAgent-0.15.0-arm64-debug.apk.part1 SakuraAgent-0.15.0-arm64-debug.apk.part2 > SakuraAgent-0.15.0-arm64-debug.apk`.
