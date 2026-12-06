# Sakura 0.14.0 — compilación local verificada

Archivo: `SakuraAgent-0.14.0-arm64-debug.apk`.

- Commit base: `e6095db758045140cfdfa4315cd85cfd53836505` (`main`)
- Compilada localmente en Kali aarch64; no es un artefacto de GitHub Actions.
- Tamaño: 82580778 bytes
- SHA-256: `a3194d9ab62d4ee6494d985801739b8d9de0565c904e5788f4594dbae6d5a4cb`
- Versión: `versionCode 16`, `versionName 0.14.0`
- NDK: `27.0.12077973`; CMake 3.31.6; LLVM 18 nativo (wrapper aarch64).
- Comandos: `gradle :app:testDebugUnitTest` y `gradle :app:assembleDebug` en verde.
- Nativo incluido: `libsakura_llm.so`, `libllama.so`, `libggml*.so` para `arm64-v8a`.
- APK debug para ARM64/Android 13+. **No probada en un teléfono físico**; el rendimiento
  y la compatibilidad real siguen pendientes de medición.
- Enviada a Telegram en 2 partes (<50 MB cada una) porque el Bot API rechazó el archivo
  completo con 413. Unir con `cat ...part0 ...part1 > SakuraAgent-0.14.0-arm64-debug.apk`.

Cambios principales: modelo inicial 0.5B (~491 MB), watchdog de carga/generación y botón
Desbloquear, respuestas locales deterministas sin modelo, apertura de cualquier app
instalada por nombre visible y `web_search` sin clave Brave (Wikipedia/DuckDuckGo Lite).
