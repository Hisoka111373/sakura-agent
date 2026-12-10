# Sakura Agent 🌸

Agente Android nativo en Kotlin/Jetpack Compose. Conserva el diseño nocturno rosa/turquesa.

**La APK no está probada en un teléfono.** La versión 0.2 compiló en GitHub Actions
y se integró en `main` mediante el [PR #3](https://github.com/Hisoka111373/sakura-agent/pull/3).
La 0.3 también pasó CI (run 43551453495) y se integró mediante PR #4. La 0.4 pasó
CI run43553143121 y se integró por PR #5. La 0.5 pasó CI43638461195 y se integró
por PR #7. La0.6 pasó CI43749469074 y se integró por PR #8. Para0.7 consulta su propio
PR/CI; las pruebas en dispositivo siguen pendientes.
El chat responde con IA solo si hay un GGUF cargado o una API configurada. Sin modelo
ofrece respuestas locales deterministas (no IA) para no quedarse mudo, y puede buscar en
la web o abrir apps instaladas tras tu confirmación.

## Ampliación 0.18 — recordatorios, listas, medios libres, audio y velocidad

- Recordatorios con notificación (también con la app cerrada), resumen diario, listas con nombre (compras, etc.),
  respuestas instantáneas (cuenta regresiva, día de la semana, elegir, contraseña, edad) y botones de copiar/compartir.
- Fotos desde el chat (Openverse), música (Openverse) y video (Internet Archive) con licencias abiertas guardados en
  Music/Sakura y Movies/Sakura; escribir y buscar en el navegador por Accesibilidad (opcional).
- Gramática GBNF: el modelo local solo puede elegir herramientas válidas; la herramienta «comando» traduce frases
  sueltas a las órdenes que Sakura ya entiende.
- Transcripción de audio local con whisper.cpp (Whisper Small recomendado, hasta 3 minutos) y modelo Qwen3 4B Instruct
  2507 recomendado para teléfonos de 8 GB.
- Velocidad: ahorro por calor y ajuste automático de hilos en la prueba de velocidad.

## Ampliación 0.17 — agente más completo

- Chat: imágenes por Internet (FLUX), estilos y variaciones; clima, noticias y resumen del día; contactos, mensajes
  (SMS/WhatsApp preparados, nunca enviados solos) y agenda; temporizadores, alarmas, mapas y ajustes; cálculos,
  conversiones y dados al instante; resumen de búsquedas leyendo las páginas, con fuentes.
- Escalado automático a un modelo en línea para consultas difíciles (si hay clave) y visión de fotos con Gemini.
- Memoria automática («me llamo…», «vivo en…») con interruptor, copia de seguridad sin claves, modo manos libres,
  voz con ánimo, atajos, widget, mascota con parpadeo, labios y expresiones, y prueba de velocidad con consejo de modelo.
- Los checkpoints de imagen y vídeo se quitaron del catálogo: la app no trae motor de difusión.

## Ampliación 0.16 — mascota única, APK desde el chat y respuestas más ágiles

- **Sin mascota en la cabecera**: queda solo la ilustración grande del Jardín, ahora con aura que
  respira, píldora de estado (Lista / Pensando / Hablando) y brillo más intenso al pensar.
- **Abrir APK desde el chat**: «abre un apk» / «instala un apk» abre el selector, analiza el archivo
  sin instalarlo y ofrece un botón «Abrir APK»; Android pide su propia confirmación.
- **Más rápido**: el texto llega al chat cada 2 tokens (antes 8), muestreo más enfocado (top-k 30,
  temperatura 0.6) y burbuja «Sakura está pensando…» mientras se prepara el contexto.
- **Router más listo**: «abre un apk», «busca …» y «abre X y busca …» se resuelven sin gastar tokens del modelo.

## Ampliación 0.15 — caché de prefijo y Jardín limpio

- **Caché de prefijo KV**: `sakura_llm.cpp` reutiliza el contexto ya evaluado entre turnos,
  con fallback a limpieza completa si el backend no permite recortar el sufijo. Reduce la
  latencia del segundo mensaje en adelante.
- **Una sola mascota**: se eliminó la mascota superpuesta del héroe y la de la tarjeta del
  Jardín; la ilustración grande saluda con una pulsación y una burbuja al abrir la página.
- **Chips en el chat vacío**: buscar en la web, abrir una app y abrir+buscar.

## Ampliación 0.14 — sin cuelgues, apps por nombre y búsqueda real

- **Modelo inicial ligero**: Qwen2.5 0.5B Instruct Q4_K_M (~491 MB) en lugar del 1.5B,
  para cargar antes y consumir menos RAM. El 1.5B y el Coder 0.5B siguen en el catálogo.
- **Watchdog de carga y generación**: si llama.cpp no responde, la carga se cancela a los
  120 s (240 s para modelos de más de 1.5 GB) y la generación tiene un límite adicional.
  Nuevo botón **Desbloquear** para liberar la UI sin reiniciar.
- **El chat siempre contesta**: sin GGUF responde con reglas locales honestas (saludo,
  ayuda, «no hay modelo») y ofrece las acciones disponibles; no inventa respuestas de IA.
- **Abrir cualquier app instalada**: «abre WhatsApp», «abre Ajustes» o «abre la calculadora»
  resuelven el nombre visible con `<queries>` (sin `QUERY_ALL_PACKAGES`) y muestran la app
  y el paquete exactos antes de abrir. «abre YouTube y busca lofi» encadena app + búsqueda.
- **Búsqueda web sin clave desde el agente**: `web_search` usa Wikipedia/DuckDuckGo Lite
  si no hay clave Brave; ya no falla por no tener clave.
- **Menos ruido en las consultas**: «busca en YouTube lofi» busca «lofi», no la frase entera.

## Ampliación 0.13 — mascota ampliada, PDF, visión y piloto automático

- **Más movimientos**: corazón, sueño, celebración con pétalos y giro, además de parpadeo,
  mirada y saludo. Animación vectorial offline, desactivable.
- **Piloto automático supervisado**: solo lecturas locales conocidas se ejecutan sin
  diálogo; red, escrituras, mensajes, instalaciones y costes siguen pidiendo confirmación.
- **PDF**: exporta el chat a un destino elegido con Android SAF, sin sobrescribir nada.
- **Visión opcional**: describe una imagen adjunta con Gemini usando tu clave cifrada;
  la imagen se envía solo tras confirmación y su texto se trata como datos no confiables.
- **Imagen/vídeo**: generación en fal.ai con tu clave (FLUX schnell, LTX 0.9.1) y
  catálogo honesto de modelos; no se publican hashes inventados de modelos locales.
- **Infraestructura**: Gradle Wrapper 8.9, CI que publica Releases en vez de hacer push
  a `main`, tests ampliados y filtro de PRs en «Issues».
- Detalles y límites: [docs/IMPROVEMENTS.md](docs/IMPROVEMENTS.md).

## Ampliación 0.12 — chat primero, búsqueda real y programación supervisada

- **Búsqueda desde el chat**: sin clave usa Wikipedia en español y DuckDuckGo Lite como
  respaldo; con clave Brave conserva Brave. Resultados como texto no confiable, sin
  apertura automática de enlaces.
- **Skills automáticas supervisadas**: frases como «busca…», «lee README.md de…»,
  «cambia X por Y en…», «descarga whisper tiny» o «recuerda…» preparan una acción
  exacta. Se puede desactivar con «Detectar herramientas desde el chat».
- **Multimedia adjunto**: hasta 4 archivos por mensaje; lectura local de EXIF, OCR de
  imágenes/fotogramas, PDF/DOCX y metadatos de audio. Sin subida por defecto y sin
  motor Whisper incluido.
- **Catálogo ampliado**: checkpoints de imagen/vídeo y modelos Whisper con SHA-256
  público; límite visual de 16 GB. Solo se descargan y verifican: Sakura no genera
  imágenes, vídeo ni transcribe audio con un motor local propio.
- **GitHub desde el chat**: lectura, árbol, issues, reemplazo exacto, creación,
  borrado, rama y pull request, siempre con revisión humana. La misma Sakura añade
  gestos «buscando» y «leyendo»; no hay otra mascota.
- Detalles y límites: [docs/FEATURES-0.12.0.md](docs/FEATURES-0.12.0.md).

## Ampliación 0.11 — edición de GitHub desde el agente y modelo rápido

- **GitHub desde el agente**: `github_edit` lee el SHA, sustituye un fragmento único y
  abre ANTES/DESPUÉS en el panel; el commit real solo se envía tras tu confirmación.
  Añadido `github_issues` (lectura) y `Listar Issues` en la pestaña GitHub.
- **Abrir apps por nombre**: `open_app_named` resuelve alias (`explorador`, `youtube`,
  `chrome`, `play store`, …) a una allowlist; encadenable con `video_search` o
  `browser_search`, siempre con una confirmación por acción.
- **Modelo local preparado**: opción opcional para descargar y verificar por SHA un
  Qwen2.5 0.5B de respaldo junto al modelo inicial y poder responder rápido sin red.
  El motor llama.cpp ya está en la APK; el GGUF es autocontenido.
- **Mascota más viva**: parpadeo doble, mechones que se balancean, rubor y polen
  flotante, además de ojos/manos/boca de 0.10. Sigue siendo vectorial, no Live2D.
- **140 skills** y CI con versión derivada de `versionName`. Ver
  [docs/FEATURES-0.11.0.md](docs/FEATURES-0.11.0.md).

## Ampliación 0.10 — Sakura viva, 136 skills y local acelerado

- **Mascota viva**: ojos que parpadean y miran, boca animada mientras habla y manos
  que saludan, dibujadas en Compose. Es animación vectorial offline, **no Live2D ni
  lip-sync real**. Se pausa en segundo plano o al desactivar Movimiento.
- **136 skills**: 43 nuevas guías locales para agente supervisado, GitHub,
  rendimiento, mascota, productividad, investigación, creatividad y vida diaria.
  Ninguna skill ejecuta herramientas por sí sola.
- **Agente con más atajos supervisados**: `github_tree`, `github_open`,
  `video_search` y `browser_search`, con validación estricta y confirmación
  individual. Las escrituras de GitHub siguen revisándose en la pestaña GitHub.
- **Local más rápido, sin medir aún en móvil**: batch 512, hilos automáticos 2–6,
  Flash Attention, caché KV Q8_0, `no_perf` y precalentamiento tras cargar. La app
  muestra los parámetros efectivos al cargar el GGUF.
- **APK en `apk/`**: CI publica `SakuraAgent-0.10.0-arm64-debug.apk`, su SHA-256 y
  un informe de build usando `GITHUB_TOKEN` de Actions. Ver
  [docs/FEATURES-0.10.0.md](docs/FEATURES-0.10.0.md).

**Pendiente**: compilación en GitHub Actions y prueba física. No se afirma mejora de
latencia hasta medirla en un teléfono ARM64.

## Ampliación 0.9 — modo local estable y control del teléfono supervisado

- **Arreglo del «se queda pensando»**: presupuesto determinista del prompt local
  (3400 caracteres en Bajo / 3000 en Alto). El mensaje nuevo se conserva siempre;
  el historial antiguo y las notas se recortan primero. El estado «Pensando» se
  limpia en éxito, error, timeout y cancelación; el deadline nativo cubre también
  el procesamiento del contexto. `Continuar` sigue siendo una petición explícita
  con borrador vacío, y el chat conserva **Local / En línea**.
- **GGUF pequeños** verificados (Qwen2.5 0.5B Q4_K_M y 1.5B Q3_K_M). Imagen y
  vídeo quedan marcados como **descarga externa**: Sakura no tiene motor local
  para ejecutarlos.
- **Teléfono bajo revisión**: búsqueda en Google en navegador externo, lectura de
  texto visible y escritura en campos seguros mediante Accesibilidad, archivos de
  una carpeta elegida con SAF, y apertura/instalación de APK con confirmación y
  permiso `REQUEST_INSTALL_PACKAGES`. Ninguna acción se ejecuta automáticamente.
  Ver [docs/FEATURES-0.9.md](docs/FEATURES-0.9.md).

## Ampliación 0.7 — Gemini, voz kawaii y respuesta acotada

- Gemini `gemini-3.1-flash-lite` comprobado con petición real y con el cliente JVM
  de Sakura: respondió «Sakura conectada». Clave NO incluida en GitHub/APK/ZIP;
  se configura oculta/cifrada en Privacidad. Botón de prueba confirmada en APIs.
- Selector **Local / En línea** visible en Chat/Agente y último proveedor online guardado.
- Pensamiento **Bajo / Alto**: contexto/salida/límite temporal local acotados;
  Gemini Flash-Lite MINIMAL/HIGH con512/2048 tokens totales. Sin pensamiento interno expuesto.
- JNI muestra progreso/fragmentos, cancelación y deadline cooperativo45/90 s.
  No es benchmark ni garantía de rapidez; prueba1.5B/Bajo si3B resulta lento.
- Avatar offline con respiración/giro/pulso de voz; pausa en segundo plano y se puede
  desactivar. Saludo, tono kawaii y lectura automática local opcional/confirmada.
- Peticiones de Chat pueden prepararse para el Agente: apps ya instaladas, buscar y
  escritura accesible en allowlist con revisión individual, no control universal.
- APK verificada se publica en `apk/` tras CI; consulta allí fuente, hashes y firma.

Ver [docs/FEATURES-0.7.md](docs/FEATURES-0.7.md) para configuración y límites reales.

## Modelo inicial y búsqueda conservados

Centro de Modelos con Qwen2.5 0.5B Q4_K_M (~491 MB) como opción inicial ligera y
Qwen2.5 1.5B Q4_K_M (~1.1 GB) como alternativa, con SHA-256 y licencia,
catálogo filtrable e importación privada. **Descarga manual confirmada y con Internet
autorizado**; no se cambia el permiso de red automáticamente. Modelo no incluido en APK.
Buscar desde Chat conserva revisión Brave o destino externo. APIs conserva campo oculto
para clave y sugerencias editables; salvo Gemini verificado, las sugerencias heredadas
no garantizan disponibilidad: usa un ID vigente de tu proveedor.

## Ampliación 0.6 — integración del agente pendiente

- Nueva pestaña **Agente**: hasta 10 propuestas por sesión con GGUF o API de texto.
  Cada petición de modelo y cada herramienta requiere revisión independiente;
  no hay bucle autónomo, espera activa ni continuación automática tras confirmar.
- JSON estricto validado: web Brave, lectura HTTPS pública, GitHub lectura, catálogo,
  descargas, mensajes, generación fal.ai, apps visibles y sesiones limitadas de pantalla.
  Reutiliza las confirmaciones existentes con registro de resultados reales en RAM.
- Conserva **Jardín, 93 skills, favoritos, chat, voz y privacidad** de main.
- Presets OpenRouter/Groq/DeepSeek/Mistral/xAI/Together/Fireworks además de los anteriores;
  claves cifradas y modelo de texto exacto configurable. No garantiza cuota gratis.
- GGUF personalizado con SHA-256 esperado obligatorio; bloquea YouTube/Googlevideo/Piped
  al iniciar descarga y en cada redirección. YouTube se abre oficialmente, no extrae streams.
- No incorpora la URL obsoleta de Pollinations ni promete imágenes gratis. Usa fal.ai
  con revisión de coste. No amplía accesibilidad a apps sensibles ni instala APK.

En modo nube, Agente puede enviar fragmentos de resultados previos (incluso GitHub privado
o inventario de apps) **solo al confirmar su JSON completo**. No comparte recuerdos,
chat ni pantalla automáticamente. Ver [docs/FEATURES-0.6.md](docs/FEATURES-0.6.md).

## Ampliación 0.5 — Jardín Sakura y 93 skills

- **Jardín**: portada con mascota anime original y flores de cerezo, avatar y
  detalles florales en la interfaz. Tres WebP empaquetados (175 KiB aprox.), sin red.
- **93 skills**: programación e ingeniería, aprendizaje, productividad,
  investigación, datos, creatividad y vida diaria. Biblioteca con buscador,
  categorías, descripciones y favoritos cifrados.
- **Selección automática de texto** por reglas locales, visible en Chat;
  se puede cambiar manualmente. Una instrucción breve guía al modelo GGUF/API.
  Elegir skill no envía ni borra el borrador; ninguna skill ejecuta herramientas.
- **Cloud con revisión**: JSON incluye la guía elegida; sigue requiriendo tu
  confirmación exacta y no incluye notas guardadas ni pantalla.

Las skills no ejecutan código/tests/shell ni garantizan especialización perfecta.
Ver [docs/FEATURES-0.5.md](docs/FEATURES-0.5.md) y [arte](docs/ARTWORK.md).

## Ampliación 0.4 — skills dentro de Sakura

- **21 skills** de texto y accesos a herramientas, sin ejecución autónoma del modelo.
- **Buscar**: prepara peticiones como «busca una canción de Maná» y revisa abrir
  YouTube/navegador/Google Play; búsqueda interna opcional con Brave Search API.
- **APIs de texto**: OpenAI, endpoint Chat Completions compatible HTTPS configurable,
  Gemini y Anthropic. Claves cifradas en Privacidad; proveedor/modelo en APIs.
  Cada petición muestra JSON completo sin clave, contexto exacto y posible coste.
  No envía recuerdos guardados, archivos ni pantalla. Local sigue siendo el defecto.
- **Pantalla**: servicio de Accesibilidad opcional y activado manualmente. Sesiones
  de búsqueda de hasta 3 minutos en YouTube/Chrome/Firefox/Play Store, DETENER fijo,
  lectura puntual y confirmación por pulsación/escritura. No cualquier APK ni UI;
  sin mensajes, pagos, login, permisos, instalación, screenshots ni gestos arbitrarios.
- **Audio autorizado**: MP3/WAV/FLAC/OGG por enlace público directo, además de
  imagen/video. No extrae canciones/videos de YouTube ni evade DRM.

Configuración, alcances reales y pruebas: [docs/FEATURES-0.4.md](docs/FEATURES-0.4.md).

## Ampliación 0.3 — herramientas con revisión humana

- **Plan:** GGUF propone JSON limitado a 6 pasos. Se valida una lista cerrada de
  herramientas; cada acción tiene vista previa y confirmación individual. No hay
  ejecución encadenada, comandos de shell ni reintentos automáticos. Si editas el
  JSON debes validarlo otra vez. Se muestra evidencia recibida, no resultados inventados.
- **Descargas:** catálogo de chat/imagen/video con revisiones y SHA-256 fijados.
  Qwen2.5 3B Q4_K_M oficial es el candidato inicial para un teléfono de 8 GB:
  **2,104,932,768 bytes (~2.10 GB / 1.96 GiB)**. Prueba 1.5B si resulta lento.
  Tamaño de archivo ≠ RAM necesaria; no hay garantía de rapidez ni compatibilidad.
- **Archivos multimedia:** URL HTTPS directa pública autorizada; imagen/video hasta
  512 MiB, 5 redirecciones máximo y 45 minutos por descarga. Se validan IPs públicas
  en el DNS usado por la conexión, sin proxies, cookies ni tokens de servicios.
  Sin extraer YouTube/HLS, entrar en cuentas ni eludir DRM. Guardado privado,
  cancelación, borrado confirmado y exportación por selector Android.
- **Mensajes:** compartir borrador con WhatsApp/Telegram para que tú elijas contacto
  y pulses Enviar, o enviar por APIs oficiales tras confirmar destinatario y texto.
  Telegram requiere bot y Chat ID permitido; **no actúa como tu cuenta personal**.
  WhatsApp requiere Business/Cloud API, token Meta y Phone Number ID: esta versión
  solo envía texto en ventana de servicio de 24 h, sin plantillas ni webhooks.
  Aceptación de la API no garantiza entrega o lectura.
- **Crear:** imagen (`fal-ai/flux/schnell`) o video (`fal-ai/ltx-video`) en fal.ai
  usando tu clave, Internet autorizado y confirmación del prompt y posible gasto.
  No envía chat ni recuerdos. No impone tope monetario; revisa tarifa/licencia y cuota
  en fal.ai. Las URLs de salida pueden ser públicas y expirar. Consultar/cancelar
  trabajo no reenvía generación; el último ID se guarda cifrado y puede recuperarse.
- **GitHub ampliado:** consultar ramas/commits/PR, crear ramas desde un SHA revisado,
  crear texto nuevo sin sobrescritura implícita, editar o borrar texto con SHA leído,
  y crear pull requests. No incluye toda la API: no borra repositorios, administra
  secretos/permisos ni mezcla PR automáticamente. Requiere permisos mínimos por acción.
- **Medición:** RAM total/disponible y PSS actual de Sakura; tiempo real de carga
  y respuesta. Son muestras, **no RAM pico ni benchmark certificado**.

**Generación visual local no instalada:** los checkpoints SD1.5/LTX del catálogo
son descargas para evaluación externa. No se cargan con llama.cpp ni convierten
Sakura en un motor de difusión. Necesitan otro runtime, componentes compatibles
y pruebas físicas; no prometemos video local rápido con 8 GB. Consulta
[docs/FEATURES-0.3.md](docs/FEATURES-0.3.md) para configuración, límites y pruebas.

## Integración en GitHub

0.2 a0.6 ya integradas por PR #3/#4/#5/#7/#8. La ampliación actual se sube a
`sakura-v0.7-companion`, base `f14435d620054c04668fa103a3e1788c998fd355`,
mediante pull request, conservando el proyecto Android original. Consulta su PR/Actions
para conocer el estado actual de integración y compilación; las verificaciones
estáticas indicadas al final no sustituyen un build Android ni pruebas físicas.

## Funciones implementadas en el código

| Área | Alcance real |
|---|---|
| Personalidad | Español, amabilidad, humor opcional y tono de compañera definidos en el prompt. El cumplimiento depende del modelo. |
| Memoria | Notas explícitas de preferencia/proyecto/avance, cifradas con AES-GCM + Android Keystore; revisión y borrado individual o total. Hasta 100 notas; últimas 12 en contexto. |
| Aprendizaje | Nivel principiante/intermedio/avanzado persistente. Adapta instrucciones al modelo; no reentrena pesos. |
| IA local | Puente JNI a llama.cpp fijado a un commit; importar, cargar, cambiar, liberar y borrar GGUF. CPU, 2048 tokens de contexto, hasta 384 de salida. |
| Programación | Importar texto UTF-8 de hasta 64 KiB y pedir explicaciones/sugerencias para Python, Java, Kotlin, HTML y JavaScript. No ejecuta ni compila código. |
| GitHub | Leer/listar, ramas/commits/PR, crear ramas y archivos, editar/borrar con SHA y crear PR; escrituras confirmadas. |
| Android | Listar/abrir apps visibles con confirmación. Pantalla: búsqueda accesible manual solo en apps permitidas, no control general. |
| APK | Revisar la APK seleccionada: paquete, versión, SDK, permisos, hashes de certificado y archivo, bibliotecas. Sin instalar, ejecutar ni extraer ZIP. No es antivirus ni verificación completa de firma. |
| Voz | Dictado on-device si Android lo ofrece; de lo contrario, requiere autorización de red. Rellena el borrador, nunca envía automáticamente. TTS con voz española instalada, priorizando local; lectura automática opcional y botón de saludo. |
| Privacidad | Red desautorizada al iniciar. Chat en RAM; memoria/credenciales cifradas. fal.ai recibe prompt visual confirmado; APIs de texto reciben contexto confirmado sin notas guardadas. No hay analítica añadida ni envío de pantalla. FLAG_SECURE. |

## Requisitos y compatibilidad

- Android **13 o posterior** (API 33+), sistema y CPU **ARM64**. No se incluye ABI de 32 bits.
- Objetivo de prueba: teléfono con 8 GB de RAM. La RAM total no garantiza RAM disponible,
  velocidad ni compatibilidad. No se puede prometer funcionamiento en cualquier celular.
- Modelo instruct/chat GGUF v2/v3 de arquitectura y plantilla admitidas por la revisión
  fijada de llama.cpp. La cabecera GGUF solo valida el formato; la carga verifica lo demás.
- Importación limitada a 2.5 GB por archivo y al espacio libre disponible. Se copia al
  almacenamiento privado; la descarga original ocupa espacio adicional.
- Contexto pequeño: solo las últimas tres parejas del chat y doce notas se incluyen.
  Si el prompt supera el límite de tokens, se muestra error; acorta el fragmento o abre nuevo chat.
- Usa modelos de fuentes confiables. Archivos GGUF/APK no confiables pueden tener riesgos
  de parser; esta app no ofrece aislamiento de seguridad contra vulnerabilidades nativas.

### Modelo inicial (descarga confirmada)

El modelo inicial recomendado desde 0.14 es
[Qwen2.5-0.5B-Instruct-GGUF](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF),
archivo `qwen2.5-0.5b-instruct-q4_k_m.gguf`, Apache 2.0. Sakura permite descargarlo desde Modelos, comprueba tamaño/SHA-256 y lo carga. El 1.5B Q4_K_M sigue disponible para equipos con más RAM. No se
redistribuyen pesos dentro del repositorio ni de la APK. Para 8 GB también puedes
probar [Qwen2.5-3B-Instruct-GGUF](https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF)
desde el catálogo; revisa su licencia. La descarga requiere confirmación y el modelo se puede borrar desde Modelos.

## Compilar desde tu computadora

1. Abre el proyecto en Android Studio con soporte para AGP 8.7.3.
2. Instala Java 17, Gradle 8.9, plataforma Android 35, Build Tools 35.0.0,
   NDK `27.2.12479018` y CMake `3.31.6`.
3. Desde la raíz, descarga la dependencia nativa fijada:

   ```bash
   bash scripts/fetch-llama.sh
   ```

   En Windows usa Git Bash para ese script. `llama.version` es la única fuente del commit.
   Se necesita Internet en esta etapa. El script no sobrescribe un checkout distinto ni
   cambios locales. `third_party/` está ignorado y no se incluye en el ZIP.

4. Configura la ruta del SDK en Android Studio o `local.properties` y ejecuta:

   ```bash
   ./gradlew --no-daemon testDebugUnitTest
   ./gradlew --no-daemon assembleDebug
   ```

   El repositorio incluye Gradle Wrapper 8.9 (`gradlew`, `gradle/wrapper/`), así que no
   necesitas instalar Gradle a mano. En Windows usa `gradlew.bat` o Git Bash. Sí necesitas
   JDK 17, Android SDK 35, NDK 27.2.12479018 y CMake 3.31.6.

5. Instala `app/build/outputs/apk/debug/app-debug.apk` en un teléfono ARM64 de prueba.
   Es una APK de depuración, no una versión firmada para tienda.

## GitHub Actions (alternativa)

El workflow `.github/workflows/build-apk.yml`
descarga llama.cpp al commit fijado, prepara SDK/NDK/CMake, ejecuta pruebas y solicita
compilar la APK ARM64. También puede iniciarse desde Actions → **Build Sakura Agent APK**
→ **Run workflow**. Descarga el artefacto `sakura-agent-debug-apk` solo si termina en verde.
Consulta Actions para comprobar su resultado; puede requerir ajustes de CI.
Se eliminó la copia redundante en `github/workflows/`, que GitHub no ejecuta.

## Primer uso

1. Instala la APK 0.18.0. Autoriza Internet y confirma la descarga inicial (~491 MB)
   desde Modelos, o importa un GGUF. Se verifica y carga; puedes cancelar. Sin modelo,
   el chat ya puede buscar y abrir apps; el botón **Desbloquear** cancela una carga colgada.
2. Privacidad → nivel, humor, voz automática opcional y carga del modelo ya instalado.
3. Memoria → guarda notas concretas. No se extraen recuerdos del chat automáticamente.
4. Chat → escribe un mensaje corto, dicta o pide «busca …». Micrófono pide permiso;
   revisa el dictado antes de enviar. La búsqueda siempre pide confirmación.
5. APIs → elige proveedor, modelo sugerido y guarda la clave cifrada; usa «Probar
   conexión» solo si aceptas la petición mínima. Local no necesita clave.
6. Herramientas → selecciona archivos o apps. No se pide acceso general al almacenamiento,
   instalación de paquetes, root ni QUERY_ALL_PACKAGES. Accesibilidad opcional solo
   si tú la activas manualmente para Pantalla; consulta la divulgación antes.

### GitHub y autorización

- Activa red en Privacidad únicamente si quieres usar funciones con Internet.
- La lectura pública puede funcionar sin token; GitHub aplica límites de consultas.
- Para un repositorio privado crea un **fine-grained personal access token** limitado a
  ese repositorio con `Contents: read`. Para commits necesita `Contents: write`.
- Introduce el token en el campo oculto de Privacidad, **nunca en el chat**. Se cifra con
  Keystore y se envía solo a `api.github.com` por HTTPS; no se siguen redirecciones.
- Leer archivo → llevar al borrador → pedir sugerencias locales → editar el contenido en
  GitHub → Revisar antes de escribir → inspeccionar ANTES/DESPUÉS → Confirmar commit.
- Crear ramas/PR requiere tus botones y confirmación. Usa una rama de trabajo.
  La confirmación de archivos indica repositorio, rama, ruta, SHA (si existe), contenido
  y mensaje. Crear PR requiere `Pull requests: write`; cambiar workflows puede requerir
  `Workflows: write` además de `Contents: write`.
- Un error o timeout de escritura obliga a releer. Comprueba GitHub antes de repetir:
  el servidor podría haber aplicado el cambio aunque no llegara la respuesta.
- Borrar el token local no lo revoca en GitHub; revócalo también en tu cuenta.

## Límites de privacidad

El interruptor de red controla acciones iniciadas por Sakura; **no es un firewall** para
servicios de Android ni apps abiertas. Un servicio local de voz es el que Android declara
on-device; si no puede reconocer español, falla sin activar una alternativa en red a
escondidas. Desautorizar red detiene la voz activa. La voz también se detiene al pasar
la app a segundo plano. La inferencia no recibe herramientas ni credenciales.

`allowBackup=false` desactiva el backup estándar. El cifrado no protege contra un teléfono
rooteado o comprometido ni garantiza borrado forense de memoria flash. Los archivos GGUF
importados están privados pero no cifrados; los originales del selector no se modifican.

## Verificación de esta entrega

- Pruebas JVM de reglas/URLs/catálogo/planes/skills/routing/protocolos/pantalla, agente, pensamiento, movimiento y piloto automático: el número exacto se informa en cada ejecución de GitHub Actions (no se fija aquí una cifra que cambia con cada versión).
- Todos los archivos Kotlin: compilación estática con API 35, dependencias AndroidX y
  plugin Compose 2.0.21 aprobada. No es un build Android de Gradle.
- C++: `g++ -fsyntax-only -Wall -Wextra -Werror` contra cabeceras del commit fijado y JNI:
  aprobado. No enlaza la biblioteca ni prueba instrucciones ARM64.
- Scripts: `bash -n` y comprobación de parche: aprobados.
- Build Android/ARM64 de0.2 a0.6 aprobado en Actions. Consulta CI del nuevo commit0.7.
- Gemini real con cliente JVM de Sakura: respuesta recibida; no equivale a prueba móvil.
- **Pendiente en dispositivo:** inferencia real, RAM pico/rendimiento, Keystore, voz,
  APK de prueba, apps, exportaciones, downloads completos y operaciones de GitHub,
  mensajería, fal.ai, Brave, APIs de texto y Accesibilidad. No se enviaron mensajes
  ni se hicieron peticiones pagadas para probar sus servicios. Solo se generó el
  dibujo decorativo solicitado para la interfaz, fuera del runtime Android.

Consulta [docs/TESTING.md](docs/TESTING.md) antes de usarla con datos o repositorios importantes.
