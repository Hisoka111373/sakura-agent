# APK de Sakura — versión 0.1

Esta carpeta contiene **solo la APK actual**. Las versiones anteriores se borraron a
petición del propietario; los archivos `BUILD-*.md` se conservan como historial.

## Versión actual

- Archivo: `SakuraAgent-0.1-arm64-debug.apk`
- Tamaño: 84.277.953 bytes (~80 MiB)
- SHA-256: `8dc611a39fe430c6bf044a10772928d0fcb5e9bfec412d28efdea3b0fe4989ce`
- Datos de compilación: `BUILD-0.1.md`
- Verificación: `sha256sum -c SHA256SUMS.txt` (dentro de `apk/`)
- Nota: el archivo se publica como **0.1**; internamente conserva `versionName 0.15.0`
  y `versionCode 17`, tal como se pidió (solo se renombró el APK).

Incluye **todas** las funciones: modelo inicial ligero Qwen2.5 0.5B (~491 MB), caché de
prefijo KV para responder más rápido en turnos siguientes, watchdog de carga/generación
con botón **Desbloquear**, respuestas locales deterministas cuando no hay modelo, apertura
de cualquier app instalada por nombre visible, «abre YouTube y busca lofi», búsqueda web
desde el chat (Wikipedia/DuckDuckGo sin clave o Brave con clave), sugerencias rápidas de
búsqueda/apertura en el chat, una sola mascota grande que saluda y se mueve al abrir el
Jardín, agente con `web_search` sin clave, GitHub, PDF, visión, piloto automático y
generación de imagen/vídeo en fal.ai con tu clave.
Es una APK **debug para ARM64 / Android 13+**. No probada en un teléfono físico.

## Versiones anteriores

Las APK `0.11.0`, `0.12.0`, `0.13.0`, `0.14.0` y `0.15.0` se eliminaron de esta carpeta a
petición del propietario. Si necesitas alguna, pide que se reconstruya desde su commit.
