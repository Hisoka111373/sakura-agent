# APK de Sakura — versión 0.1

Esta carpeta contiene **solo la APK actual**. Las versiones anteriores se borraron a
petición del propietario; los archivos `BUILD-*.md` se conservan como historial.

## Versión actual

- Archivo: `SakuraAgent-0.16-arm64-debug.apk` (la sube el CI en cada build de main)
- Tamaño: 83.024.122 bytes (~79 MiB)
- SHA-256: `d40bdfd33ca0bb784bf679183f69c1e9afe62db96fd6a7e30d1bb3f4df6581df`
- Datos de compilación: `BUILD-0.1.md`
- Verificación: `sha256sum -c SHA256SUMS.txt` (dentro de `apk/`)
- **Compatible con Android 10+ (minSdk 29)**. Esta compilación corrige el «error de
  análisis» de la versión anterior, que exigía Android 13 (minSdk 33).
- Nota: el archivo se publica como **0.1**; internamente conserva `versionName 0.15.0`
  y `versionCode 17`.

Incluye **todas** las funciones: modelo inicial ligero Qwen2.5 0.5B (~491 MB), caché de
prefijo KV para responder más rápido en turnos siguientes, watchdog de carga/generación
con botón **Desbloquear**, respuestas locales deterministas cuando no hay modelo, apertura
de cualquier app instalada por nombre visible, «abre YouTube y busca lofi», búsqueda web
desde el chat (Wikipedia/DuckDuckGo sin clave o Brave con clave), sugerencias rápidas de
búsqueda/apertura en el chat, una sola mascota grande que saluda y se mueve al abrir el
Jardín, agente con `web_search` sin clave, GitHub, PDF, visión, piloto automático y
generación de imagen/vídeo en fal.ai con tu clave.
Es una APK **debug para ARM64 / Android 10+**. No probada en un teléfono físico.

## Versiones anteriores

Las APK `0.11.0`, `0.12.0`, `0.13.0`, `0.14.0` y `0.15.0` se eliminaron de esta carpeta a
petición del propietario. Si necesitas alguna, pide que se reconstruya desde su commit.
