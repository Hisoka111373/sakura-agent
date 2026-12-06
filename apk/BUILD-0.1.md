# Sakura 0.1 — compilación local verificada (compatible Android 10+)

Archivo: `SakuraAgent-0.1-arm64-debug.apk`.

- Compilada localmente en Kali aarch64; no es un artefacto de GitHub Actions.
- Comando: `./gradlew :app:assembleDebug` en verde (Gradle Wrapper 8.9, AGP 8.7.3).
- Tamaño: 83024122 bytes
- SHA-256: `d40bdfd33ca0bb784bf679183f69c1e9afe62db96fd6a7e30d1bb3f4df6581df`
- Versión interna: `versionCode 17`, `versionName 0.15.0` (el archivo se publica como 0.1).
- **minSdk 29 (Android 10+)**: corrige el «error de análisis» que daba la compilación
  anterior, que exigía Android 13 (minSdk 33).
- NDK: `27.0.12077973`; CMake 3.31.6 (aviso CXX5304 por aliases); LLVM 18 nativo (wrapper aarch64).
- Nativo incluido: `libsakura_llm.so`, `libllama.so`, `libggml*.so` para `arm64-v8a`.
- APK debug para ARM64/Android 10+. **No probada en un teléfono físico**; el rendimiento
  y la compatibilidad real siguen pendientes de medición.

Correcciones de compatibilidad para Android 10+:

- Sustituido `InputStream.readNBytes` (solo API 33) por el helper propio `readUpTo` en las
  lecturas de archivos, modelos, adjuntos y respuestas HTTP.
- El dictado on-device (`SpeechRecognizer.isOnDeviceRecognitionAvailable` /
  `createOnDeviceSpeechRecognizer`, API 31) ahora se usa solo si el sistema es API 31+; en
  Android 10/11/12 se usa el reconocedor normal del sistema.

Contenido (build 0.15.0):

- Caché de prefijo KV en `sakura_llm.cpp`: reutiliza el contexto ya evaluado entre turnos,
  con fallback a limpieza completa si el backend no permite recortar el sufijo. Debe reducir
  la latencia del segundo mensaje en adelante y la sensación de «se quedó pensando».
- Una sola mascota: se eliminó la mascota superpuesta del héroe y la de la tarjeta del
  Jardín. La ilustración grande saluda con una pulsación y una burbuja de frase al abrir
  la página; tocarla reproduce el saludo.
- Chip de sugerencias en el chat vacío: buscar en la web, abrir una app y abrir+buscar.
- Se conserva la búsqueda web sin clave y la apertura de apps por nombre visible.

Las versiones anteriores de la APK se borraron de `apk/` a petición del propietario, junto
con sus releases y tags en GitHub.
