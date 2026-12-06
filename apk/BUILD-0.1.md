# Sakura 0.1 — compilación local verificada (build interno 0.15.0)

Archivo: `SakuraAgent-0.1-arm64-debug.apk`.

- Compilada localmente en Kali aarch64; no es un artefacto de GitHub Actions.
- Comando: `./gradlew :app:assembleDebug` en verde (Gradle Wrapper 8.9, AGP 8.7.3).
- Tamaño: 84277953 bytes
- SHA-256: `8dc611a39fe430c6bf044a10772928d0fcb5e9bfec412d28efdea3b0fe4989ce`
- Versión interna: `versionCode 17`, `versionName 0.15.0` (el archivo se publica como 0.1).
- NDK: `27.0.12077973`; CMake 3.31.6 (aviso CXX5304 por aliases); LLVM 18 nativo (wrapper aarch64).
- Nativo incluido: `libsakura_llm.so`, `libllama.so`, `libggml*.so` para `arm64-v8a`.
- APK debug para ARM64/Android 13+. **No probada en un teléfono físico**; el rendimiento
  y la compatibilidad real siguen pendientes de medición.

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
