package com.sakura.agent

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Night = Color(0xFF100D1C)
private val Panel = Color(0xFF1B172B)
private val Pink = Color(0xFFFF79B9)
private val Aqua = Color(0xFF73E6E0)
private val Ink = Color(0xFFF7EFF8)

/** Pending launcher shortcut / widget action; consumed once by SakuraScreen. */
internal val quickAction = mutableStateOf<String?>(null)

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        quickAction.value = QuickActions.valid(intent.action)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) quickAction.value = QuickActions.valid(intent?.action)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Pink, secondary = Aqua,
                background = Night, surface = Panel, onPrimary = Night, onBackground = Ink, onSurface = Ink)) {
                SakuraScreen()
            }
        }
    }
}

@Composable
private fun SakuraScreen(vm: SakuraViewModel = viewModel()) {
    val context = LocalContext.current
    val voice = remember(context) { SakuraVoice(context, { if (!vm.busy) { vm.draft = WakeWord.strip(it); if (vm.handsFree) vm.send() } }, vm::notice) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(vm.explicitSpeech) {
        if(vm.explicitSpeech.isNotEmpty()) {
            val text=vm.consumeExplicitSpeech()
            if(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) voice.speak(text,false,vm.kawaii,localOnly=true,mood=vm.companionEvent)
        }
    }
    LaunchedEffect(vm.pendingSpeech) {
        if(vm.pendingSpeech.isNotEmpty()) {
            val speech=vm.consumeSpeech()
            if(vm.autoVoice && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) voice.speak(speech,false,vm.kawaii,localOnly=true,mood=vm.companionEvent)
        }
    }
    LaunchedEffect(vm.autoVoice) { if(!vm.autoVoice) voice.stop() }
    DisposableEffect(voice, lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) voice.stop() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); voice.close() }
    }
    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) voice.dictate(vm.internetAllowed) else vm.notice("Sin permiso de micrófono. Puedes escribir.")
    }
    val quick = quickAction.value
    LaunchedEffect(quick) {
        if (quick == null) return@LaunchedEffect
        quickAction.value = null
        vm.page = "Chat"
        when (quick) {
            QuickActions.SEARCH -> if (!vm.busy) vm.draft = "busca "
            QuickActions.DICTATE -> if (!vm.busy) {
                if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                    voice.dictate(vm.internetAllowed)
                else audioPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
    LaunchedEffect(vm.messages.size, voice.speaking, vm.busy, vm.handsFree) {
        if (vm.handsFree && !vm.busy && !voice.speaking && vm.page == "Chat" && vm.messages.lastOrNull()?.fromSakura == true) {
            kotlinx.coroutines.delay(900)
            if (vm.handsFree && !vm.busy && !voice.speaking && !voice.isListening) {
                if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) voice.dictate(vm.internetAllowed)
                else audioPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
    var confirmation by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val confirm: (String, () -> Unit) -> Unit = { text, action -> confirmation = text to action }
    val chooseModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::importModel) }
    val chooseCode = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::importSource) }
    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> if (uri != null) vm.exportBackup(uri) }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importBackup(uri) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val retry = vm.permissionHandled()
        if (granted && retry != null && !vm.busy) { vm.draft = retry; vm.skills.routeChatAction(retry) }
        else if (!granted) vm.notice("Sin ese permiso no puedo hacerlo. Puedes darlo en Ajustes de Android > Apps > Sakura Agent.")
    }
    LaunchedEffect(vm.permissionRequest) { vm.permissionRequest?.let { askPermission.launch(it.first) } }
    val chooseApk = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.inspectApk(uri) else vm.apkPickCancelled() }
    LaunchedEffect(vm.apkPickRequested) {
        if (vm.apkPickRequested) { vm.apkPickHandled(); chooseApk.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")) }
    }
    val chooseAttachments = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        if (uris.size > 4) vm.notice("Máximo 4 adjuntos por mensaje; se tomaron los 4 primeros.")
        vm.attachFiles(uris.take(4))
    }
    val store = remember(context) { PrivateStore(context.applicationContext) }
    var phoneFolder by remember { mutableStateOf(store.read(PHONE_FOLDER_KEY)) }
    val chooseFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { selected ->
            vm.workFeature("Guardando carpeta elegida…") {
                withContext(Dispatchers.IO) {
                    try { context.contentResolver.takePersistableUriPermission(selected, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                    catch (e: SecurityException) { throw IllegalStateException("Android no concedió acceso persistente a esa carpeta; elige otra.", e) }
                    store.write(PHONE_FOLDER_KEY, selected.toString())
                }
                phoneFolder = selected.toString()
                vm.notice("Carpeta guardada localmente. Solo se accede a ella cuando confirmas una lectura.")
            }
        }
    }
    var exportFile by remember { mutableStateOf<DownloadedFile?>(null) }
    val exportDownload = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val selected = exportFile
        exportFile = null
        if (uri != null && selected != null) vm.features.export(selected,uri)
    }
    var pdfPayload by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    val exportPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val data = pdfPayload
        pdfPayload = null
        if (uri != null && data != null) vm.exportPdf(uri, data.first, data.second)
    }

    CompositionLocalProvider(LocalMascotMotion provides vm.mascotMotion, LocalMascotSpeaking provides voice.speaking,
        LocalCompanionEvent provides vm.companionEvent, LocalCompanionSequence provides vm.companionSequence) {
    Surface(Modifier.fillMaxSize(), color = Night) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding().padding(18.dp)) {
            if(vm.page != "Chat") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("SAKURA AGENT", color = Pink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text(if(vm.skills.config.provider != "Local") "API opcional · ${vm.skills.config.provider}" else if (vm.loadedModel != null) "IA local · ${vm.level}" else "Tu espacio para aprender y crear", color = Aqua, fontSize = 12.sp)
                }
                TextButton(onClick = { voice.stop(); vm.notice("Voz detenida.") }) { Text("Silencio") }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("Jardín", "Chat", "Modelos", "Skills", "APIs", "Buscar", "Agente", "Privacidad", "Plan", "Memoria", "Descargas", "Crear", "Mensajes", "Herramientas", "Archivos", "Pantalla", "GitHub").forEach { page ->
                    FilterChip(selected = vm.page == page, onClick = { vm.page = page }, label = { Text(page) })
                }
            }
            }
            if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if(vm.page != "Chat" || vm.busy || vm.status.startsWith("Error:")) Text(vm.status, color = Aqua, fontSize = 12.sp, maxLines=2, modifier = Modifier.padding(vertical = 4.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (vm.page) {
                    "Jardín" -> GardenPage(vm, confirm)
                    "Agente" -> AgentPage(vm)
                    "Chat" -> ChatPage(vm,voice.speaking,vm::speakGreeting, { message -> voice.speak(message, vm.internetAllowed,vm.kawaii,mood=vm.companionEvent) }, {
                        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                            voice.dictate(vm.internetAllowed)
                        else audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }, { voice.stop(); vm.send() }, { chooseAttachments.launch("*/*") }, confirm)
                    "Memoria" -> MemoryPage(vm, confirm, { exportBackup.launch("sakura-copia.json") }, { importBackup.launch(arrayOf("application/json", "*/*")) })
                    "Modelos" -> ModelsPage(vm, { chooseModel.launch(arrayOf("*/*")) }, confirm)
                    "Herramientas" -> ToolsPage(vm, { chooseCode.launch(arrayOf("*/*")) }, { chooseApk.launch(arrayOf("*/*")) }, confirm)
                    "Archivos" -> FilesPage(vm, phoneFolder, { chooseFolder.launch(null) })
                    "GitHub" -> GithubPage(vm)
                    "Skills" -> SkillsPage(vm)
                    "Buscar" -> SearchPage(vm)
                    "Pantalla" -> ScreenPage(vm)
                    "APIs" -> TextApiPage(vm)
                    "Plan" -> PlanPage(vm)
                    "Descargas" -> DownloadsPage(vm, { file ->
                        confirm("Exportar una copia de ${file.name} a la ubicación que elijas. Fuera del almacenamiento privado, otras apps pueden acceder a ella.") {
                            exportFile = file; exportDownload.launch(file.name)
                        }
                    })
                    "Crear" -> CreateMediaPage(vm,confirm)
                    "Mensajes" -> MessagesPage(vm,confirm)
                    "Privacidad" -> PrivacyPage(vm,confirm,{ voice.stop(); vm.setInternet(it) }) {
                        confirm("Crear un PDF con el chat actual en la ubicación que elijas. El archivo queda fuera del almacenamiento privado de Sakura; otras apps con acceso a esa carpeta podrían leerlo.") {
                            pdfPayload = "Chat Sakura" to vm.messages.map { "${if (it.fromSakura) "Sakura" else "Tú"}: ${it.text}" }
                            exportPdf.launch("sakura-chat.pdf")
                        }
                    }
                }
            }
        }
    }

    }
    confirmation?.let { (text, action) ->
        AlertDialog(onDismissRequest = { confirmation = null }, title = { Text("Confirmar acción") },
            text = { Text(text) }, dismissButton = { TextButton(onClick = { confirmation = null }) { Text("Cancelar") } },
            confirmButton = { Button(enabled = !vm.busy, onClick = { confirmation = null; action() }) { Text("Confirmar") } })
    }
    vm.pendingEdit?.let { edit ->
        AlertDialog(onDismissRequest = vm::dismissEdit, title = { Text("Escribir en GitHub") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text("Se creará un commit REAL en ${edit.source.owner}/${edit.source.repo}, rama ${edit.source.branch}. No es un pull request.", color = Pink)
                    Text("Archivo: ${edit.source.path}\nSHA leído: ${edit.source.sha}\nCommit: ${edit.message}")
                    Text("ANTES", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                    SelectionContainer { Text(edit.source.text, fontFamily = FontFamily.Monospace, fontSize = 12.sp) }
                    Text("DESPUÉS", fontWeight = FontWeight.Bold, color = Aqua, modifier = Modifier.padding(top = 12.dp))
                    SelectionContainer { Text(edit.replacement, fontFamily = FontFamily.Monospace, fontSize = 12.sp) }
                    Text("Solo confirma si revisaste todo el cambio. Se enviará el contenido a GitHub por Internet.")
                }
            }, dismissButton = { TextButton(onClick = vm::dismissEdit) { Text("Cancelar") } },
            confirmButton = { Button(enabled = !vm.busy && vm.internetAllowed && vm.hasToken, onClick = vm::confirmEdit) { Text("Confirmar commit") } })
    }
    vm.features.pending?.let { action ->
        AlertDialog(onDismissRequest = vm.features::dismiss, title = { Text("Revisar acción completa") },
            text = { Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                SelectionContainer { Text(action.preview, fontSize = 13.sp) }
                Text("Solo esta acción. No continúa automáticamente con el siguiente paso.",color = Aqua)
            } },
            dismissButton = { TextButton(onClick = vm.features::dismiss) { Text("Cancelar") } },
            confirmButton = { Button(enabled = !vm.busy && (!action.network || vm.internetAllowed), onClick = vm.features::confirm) { Text("Confirmar esta acción") } })
    }
}

@Composable
private fun ChatPage(vm: SakuraViewModel, speaking: Boolean, greet: () -> Unit, speak: (String) -> Unit, dictate: () -> Unit, send: () -> Unit,
    attach: () -> Unit, confirm: (String, () -> Unit) -> Unit) {
    var options by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            FilterChip(vm.skills.config.provider=="Local",{vm.skills.selectEngine(true)},enabled=!vm.busy,label={Text("Local")})
            Spacer(Modifier.width(6.dp))
            FilterChip(vm.skills.config.provider!="Local",{vm.skills.selectEngine(false)},enabled=!vm.busy,label={Text("En línea")})
            Spacer(Modifier.weight(1f))
            Box {
                TextButton(onClick={options=true}) { Text("Opciones") }
                DropdownMenu(options,{options=false}) {
                    DropdownMenuItem(text={Text("Voz / esfuerzo / mascota")},onClick={options=false;settings=true})
                    DropdownMenuItem(text={Text("Ver aviso completo")},onClick={options=false;notice=true})
                    DropdownMenuItem(text={Text("Nuevo chat")},enabled=!vm.busy,onClick={options=false;confirm("Borrar chat y borrador; las notas se conservan.",vm::clearChat)})
                    DropdownMenuItem(text={Text("Desbloquear si se colgó")},onClick={options=false;vm.forceUnstick()})
                    listOf("Jardín","Modelos","Skills","APIs","Agente","Privacidad","Buscar","Memoria","Herramientas","Crear","GitHub","Descargas","Mensajes","Plan","Archivos","Pantalla").forEach { page ->
                        DropdownMenuItem(text={Text(page)},onClick={options=false;vm.page=page})
                    }
                }
            }
        }
        if(vm.skills.config.provider=="Local" && vm.loadedModel==null) {
            TextButton(onClick={vm.page="Modelos"}) { Text("Carga un modelo local 0.5B en Modelos") }
            Text("Sin modelo también puedo buscar en la web, abrir apps instaladas y recordar notas.", color=Aqua, fontSize=11.sp, modifier=Modifier.padding(horizontal=12.dp))
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), reverseLayout=true,verticalArrangement=Arrangement.spacedBy(10.dp)) {
            if(vm.generating && vm.partialReply.isEmpty()) item(key="thinking") { ThinkingBubble(vm.status) }
            if(vm.partialReply.isNotEmpty()) item(key="partial") { Card { SelectionContainer { Text(MarkdownLite.annotate(vm.partialReply),Modifier.padding(12.dp)) } } }
            // Stable keys: a new message no longer re-composes (and re-decodes images of) every bubble above it.
            val shown = vm.messages
            items(shown.size, key = { "m${shown.size - 1 - it}" }) { position ->
                val message = shown[shown.size - 1 - position]
                MessageBubble(vm, message) { speak(message.text) }
            }
            if(vm.messages.isEmpty()) item(key="empty") { Text("Hola, soy Sakura. ¿En qué te ayudo?\n\nPrueba: «busca recetas de ramen», «abre WhatsApp», «abre YouTube y busca lofi», «lee README.md de usuario/repo».",color=Aqua,modifier=Modifier.padding(12.dp)) }
        }
        if(vm.messages.isEmpty() && vm.draft.isBlank() && !vm.busy) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=6.dp), horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                AssistChip(onClick={vm.draft="busca "}, label={Text("Buscar en la web")}, leadingIcon={ Icon(Icons.Default.Search,"",tint=Aqua) })
                AssistChip(onClick={vm.draft="abre "}, label={Text("Abrir una app")})
                AssistChip(onClick={vm.draft="abre YouTube y busca "}, label={Text("Abrir y buscar")})
                AssistChip(onClick={vm.draft="abre un apk"}, label={Text("Abrir un APK")})
            }
        }
        vm.apkOfferUri?.let { uri ->
            val ctx = LocalContext.current
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Button(enabled=!vm.busy,onClick={
                    vm.features.prepare("ABRIR APK DESDE EL CHAT\nURI exacta: $uri\nAndroid pedirá su propia confirmación para ver/instalar. Sakura NO verifica seguridad, firma ni compatibilidad; no es instalación silenciosa.",false) {
                        withContext(Dispatchers.Main) {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                        vm.clearApkOffer()
                        "Android aceptó abrir la APK; Sakura no ha instalado ni verificado nada."
                    }
                }) { Text("Abrir APK") }
                TextButton(onClick=vm::clearApkOffer) { Text("Descartar") }
            }
        }
        if(vm.attachments.isNotEmpty()) {
            Text("Adjuntos que se incluirán en la próxima respuesta (texto leído en el teléfono):", color=Aqua, fontSize=12.sp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                vm.attachments.forEachIndexed { index, item ->
                    FilterChip(selected=true,onClick={},enabled=false,label={Text("${item.kind}: ${item.name}".take(48))},
                        trailingIcon={ IconButton(enabled=!vm.busy,onClick={vm.removeAttachment(index)}) { Icon(Icons.Default.Close,"Quitar ${item.name}",tint=Pink) } })
                }
            }
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            if(vm.generating) TextButton(onClick=vm::cancelGeneration) { Text("Detener") }
            else if(vm.busy && vm.skills.config.provider!="Local") TextButton(onClick=vm.skills::cancel) { Text("Cancelar") }
            if(vm.busy || vm.generating) TextButton(onClick=vm::forceUnstick) { Text("Desbloquear") }
            if(CompanionPolicy.canContinue(vm.messages,vm.draft)) TextButton(enabled=!vm.busy,onClick=vm::continueAnswer) { Text("Continuar") }
        }
        Row(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(20.dp)).padding(6.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton(enabled=!vm.busy,onClick=attach) { Icon(Icons.Default.AttachFile,"Adjuntar imagen, vídeo, audio o documento",tint=Aqua) }
            IconButton(enabled=!vm.busy,onClick=dictate) { Icon(Icons.Default.Mic,"Dictar",tint=Aqua) }
            OutlinedTextField(vm.draft,{vm.draft=it},enabled=!vm.busy,modifier=Modifier.weight(1f),placeholder={Text("Escribe o pide: busca…, abre una app…, lee GitHub…")},maxLines=3)
            IconButton(enabled=!vm.busy && vm.draft.isNotBlank(),onClick=send) { Icon(Icons.AutoMirrored.Filled.Send,"Enviar",tint=Pink) }
        }
    }
    if(notice) AlertDialog(onDismissRequest={notice=false},title={Text("Aviso")},text={Text(vm.status.ifBlank { "Sin avisos." })},confirmButton={TextButton(onClick={notice=false}) { Text("Cerrar") }})
    if(settings) AlertDialog(onDismissRequest={settings=false},title={Text("Opciones del chat")},text={
        Column(Modifier.verticalScroll(rememberScrollState())) {
            EngineSelector(vm)
            Text("Bajo: respuesta corta y directa. Alto: más detalle. Las skills guían el texto; las herramientas requieren confirmación.")
            Text("Skill: ${vm.skills.selected()?.name ?: vm.skills.activeSkill}")
            TextButton(onClick={vm.skills.automatic()}) { Text("Skills automáticas") }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Detectar herramientas desde el chat",Modifier.weight(1f),fontSize=13.sp)
                Switch(checked=vm.chatAutoTools,enabled=!vm.busy,onCheckedChange={vm.updateChatAutoTools(it)})
            }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Acciones rápidas (sin diálogo)",Modifier.weight(1f),fontSize=13.sp)
                Switch(checked=vm.fastActions,enabled=!vm.busy,onCheckedChange={vm.updateFastActions(it)})
            }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Modo manos libres (voz continua)",Modifier.weight(1f),fontSize=13.sp)
                Switch(checked=vm.handsFree,onCheckedChange={ vm.updateHandsFree(it); if(it) dictate() })
            }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Aprender de mí (nombre, ciudad, gustos)",Modifier.weight(1f),fontSize=13.sp)
                Switch(checked=vm.autoLearn,enabled=!vm.busy,onCheckedChange={vm.updateAutoLearn(it)})
            }
            Text("Si está activo, frases como «busca…», «abre WhatsApp», «abre YouTube y busca lofi», «lee README.md de…», «descarga Whisper» o «dibuja un gato» abren una revisión antes de cualquier red o apertura. Sin modelo, el chat responde con texto local determinista (no IA).",fontSize=12.sp)
            Text("Piloto automático: ${if (vm.autopilot) "activo solo para lecturas locales" else "desactivado"}. Cambia esto en Privacidad.",fontSize=12.sp)
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                TextButton(onClick={vm.playfulCompanion()}) { Text("¡Saltito!") }
                TextButton(onClick={vm.companionGesture("Corazón")}) { Text("Corazón") }
                TextButton(onClick={vm.companionGesture("Dormir")}) { Text("Dormir") }
                TextButton(onClick={vm.companionGesture("Celebrar")}) { Text("Celebrar") }
                TextButton(onClick={vm.companionGesture("Girar")}) { Text("Girar") }
            }
            Text(vm.companionPhrase)
            TextButton(onClick={vm.mascotPreferences(vm.kawaii,!vm.mascotMotion,vm.autoVoice)}) { Text(if(vm.mascotMotion) "Desactivar movimiento" else "Activar movimiento") }
            TextButton(onClick={if(vm.autoVoice) vm.updateAutoSpeak(false) else confirm("Voz española local automática, solo en primer plano; pueden oírla otras personas.") { vm.updateAutoSpeak(true) }}) { Text(if(vm.autoVoice) "Voz auto: sí" else "Voz auto: no") }
        }
    },confirmButton={TextButton(onClick={settings=false}) { Text("Cerrar") }})
}

@Composable
private fun MessageBubble(vm: SakuraViewModel, message: ChatMessage, onSpeak: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.fromSakura) Arrangement.Start else Arrangement.End, verticalAlignment = Alignment.Bottom) {
        Card(Modifier.fillMaxWidth(if (message.fromSakura) 0.82f else 0.92f), colors = CardDefaults.cardColors(containerColor = if (message.fromSakura) Panel else Pink.copy(alpha = 0.18f)), shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    message.image?.let { path ->
                        // Decoded off the main thread so several photos in a row do not make the chat stutter.
                        val bitmap = androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, path) {
                            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                try {
                                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    BitmapFactory.decodeFile(path, bounds)
                                    val sample = Integer.highestOneBit((maxOf(bounds.outWidth, bounds.outHeight) / 1024).coerceAtLeast(1))
                                    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
                                } catch (_: Throwable) { null }
                            }
                        }.value
                        if (bitmap != null) Image(bitmap.asImageBitmap(), "Imagen generada por Sakura",
                            Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Fit)
                    }
                    val styled = remember(message.text, message.fromSakura) { if (message.fromSakura) MarkdownLite.annotate(message.text) else AnnotatedString(message.text) }
                    SelectionContainer { Text(styled, color = if (message.fromSakura) Ink else Pink, fontSize = 15.sp) }
                }
                if (message.fromSakura) {
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    Column {
                        IconButton(onClick = onSpeak) { Icon(Icons.AutoMirrored.Filled.VolumeUp, "Leer respuesta", tint = Aqua) }
                        IconButton(onClick = {
                            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("Sakura", message.text))
                            android.widget.Toast.makeText(ctx, "Copiado", android.widget.Toast.LENGTH_SHORT).show()
                        }) { Icon(Icons.Filled.ContentCopy, "Copiar respuesta", tint = Aqua) }
                        IconButton(onClick = {
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, message.text)
                            ctx.startActivity(android.content.Intent.createChooser(send, "Compartir").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                        }) { Icon(Icons.Filled.Share, "Compartir respuesta", tint = Aqua) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryPage(vm: SakuraViewModel, confirm: (String, () -> Unit) -> Unit, exportBackup: () -> Unit, importBackup: () -> Unit) {
    var kind by remember { mutableStateOf("Preferencia") }
    var note by remember { mutableStateOf("") }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Info("Memoria cifrada en este teléfono. Sakura anota datos personales claros si activas «Aprender de mí» en el chat, y tú puedes añadir notas. Recibe como contexto las últimas 12; puedes revisar y borrar las 100 permitidas.") }
        item { Row { TextButton(enabled = !vm.busy, onClick = exportBackup) { Text("Exportar copia") }; TextButton(enabled = !vm.busy, onClick = importBackup) { Text("Importar copia") } } }
        item {
            Column {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("Preferencia", "Proyecto", "Avance").forEach {
                        FilterChip(selected = kind == it, onClick = { kind = it }, label = { Text(it) }, modifier = Modifier.padding(end = 5.dp))
                    }
                }
                Field("Nota (máximo 500 caracteres)", note, { note = it.take(500) }, !vm.busy, singleLine = false)
                Button(enabled = !vm.busy && note.isNotBlank(), onClick = { vm.addMemory(kind, note) { note = "" } }) { Text("Guardar recuerdo") }
            }
        }
        items(vm.memories, key = { it.id }) { memory ->
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(memory.kind, color = Aqua, fontWeight = FontWeight.Bold)
                    SelectionContainer { Text(memory.text) }
                    TextButton(enabled = !vm.busy, onClick = { confirm("Borrar esta nota: ${memory.text}", { vm.deleteMemory(memory.id) }) }) { Text("Borrar nota") }
                }
            }
        }
        item { TextButton(enabled = !vm.busy && vm.memories.isNotEmpty(), onClick = { confirm("Borrar todos los recuerdos guardados. No se puede deshacer.", vm::clearMemories) }) { Text("Borrar toda la memoria") } }
    }
}

@Composable
private fun ModelsPage(vm: SakuraViewModel, choose: () -> Unit, confirm: (String, () -> Unit) -> Unit) {
    val context = LocalContext.current
    var catalogQuery by remember { mutableStateOf("") }
    val catalog = ModelCatalog.entries.filter { model ->
        catalogQuery.isBlank() || listOf(model.title, model.category, model.license).any {
            it.contains(catalogQuery.trim(), ignoreCase = true)
        }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Info("Si incluso hola agotó el tiempo, prueba Qwen 0.5B (≈491 MB), carga el modelo y usa Bajo. Los checkpoints de imagen/vídeo son descargas externas: Sakura no trae motor de difusión, por eso no se pueden usar aquí. Para crear imágenes pídelas en el chat («dibuja un gato astronauta»): Sakura las genera por Internet con FLUX (gratis, o con tu clave fal.ai para mejor calidad).") }
        item { Row(verticalAlignment = Alignment.CenterVertically) { Button(enabled = !vm.busy && vm.loadedModel != null, onClick = vm::benchmark) { Text("Prueba de velocidad") }; Text(vm.benchmarkResult, Modifier.padding(start = 8.dp), fontSize = 12.sp) } }
        item { StarterModelCard(vm, confirm) }
        item { Info("Motor llama.cpp en CPU · Android 13+ ARM64. El modelo inicial se descarga una vez y queda en el almacenamiento privado; la APK no incluye pesos. Archivo ≠ memoria necesaria. No se promete rapidez. Importación: 2.5 GB; contexto: 2048 tokens.") }
        item { Row { TextButton(onClick = { vm.page = "Descargas" }) { Text("Descargas y GGUF personalizado") }; TextButton(enabled = !vm.busy, onClick = vm::memoryStats) { Text("Medir RAM actual") } } }
        item { Button(enabled = !vm.busy, onClick = choose) { Text("Importar GGUF seleccionado · local") } }
        item { Text("Modelos instalados", color = Pink, fontWeight = FontWeight.Bold) }
        items(vm.models, key = { it.id }) { model ->
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(model.name, color = Pink, fontWeight = FontWeight.Bold)
                    Text("${model.bytes / (1024 * 1024)} MiB · ${if (vm.loadedModel?.id == model.id) "cargado" else "en almacenamiento privado"}${if (StarterModel.matches(model.name)) " · modelo inicial" else ""}")
                    Row {
                        TextButton(enabled = !vm.busy && vm.loadedModel?.id != model.id, onClick = { confirm("Cargar ${model.name}. Se liberará el modelo anterior y se borrará el chat abierto al completar la carga.", { vm.loadModel(model) }) }) { Text("Cargar") }
                        TextButton(enabled = !vm.busy, onClick = { confirm("Borrar ${model.name} de Sakura y liberarlo si está cargado. Tu archivo original no cambia.", { vm.deleteModel(model) }) }) { Text("Borrar archivo") }
                    }
                }
            }
        }
        item { TextButton(enabled = !vm.busy && vm.loadedModel != null, onClick = vm::unloadModel) { Text("Liberar modelo de RAM") } }
        item { HorizontalDivider() }
        item { Text("Catálogo para descargar", color = Pink, fontWeight = FontWeight.Bold) }
        item { Field("Filtrar catálogo por nombre, tipo o licencia", catalogQuery, { catalogQuery = it.take(80) }, true) }
        items(catalog, key = { it.url }) { model ->
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(model.title, color = Pink, fontWeight = FontWeight.Bold)
                    Text("${model.category} · ${"%.2f".format(model.bytes / 1e9)} GB · ${model.license}", fontSize = 12.sp)
                    Text(model.warning, fontSize = 12.sp)
                    SelectionContainer { Text(model.card, fontSize = 11.sp) }
                    Row {
                        TextButton(enabled = !vm.busy, onClick = {
                            try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(model.card))); vm.notice("Se abrió la tarjeta externa; revisa licencia y condiciones.") }
                            catch (_: Exception) { vm.notice("No hay navegador disponible.") }
                        }) { Text("Tarjeta / licencia") }
                        Button(enabled = !vm.busy && vm.internetAllowed, onClick = { vm.features.prepareDownload(model.url, "Modelo", model) }) {
                            Text(if (model.category == "Chat") "Descargar y luego cargar" else "Descargar")
                        }
                    }
                }
            }
        }
        if (vm.features.downloading) item {
            Column {
                Text(vm.features.transfer)
                OutlinedButton(onClick = vm.features::cancelDownload) { Text("Cancelar descarga") }
            }
        }
    }
}

private data class LaunchableApp(val label: String, val packageName: String, val activity: String)

@Composable
private fun ToolsPage(vm: SakuraViewModel, chooseCode: () -> Unit, chooseApk: () -> Unit,
    confirm: (String, () -> Unit) -> Unit) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf(emptyList<LaunchableApp>()) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Info("Estas herramientas se ejecutan solo con tus botones y requieren revisar una vista previa. Sakura no puede activar acciones desde una respuesta del modelo sin tu confirmación. Analizar no ejecuta código; abrir o instalar una APK pide tu confirmación y la de Android.") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !vm.busy, onClick = chooseCode) { Text("Seleccionar código · local") }
                Text("Python, Java, Kotlin, HTML y JavaScript: lectura de texto y ayuda mediante el modelo. No es un compilador ni un depurador ejecutable.", fontSize = 13.sp)
                Button(enabled = !vm.busy, onClick = chooseApk) { Text("Analizar APK seleccionada · local") }
                Text("APK seleccionada: ${vm.selectedApkUri ?: "ninguna"}", color = Aqua, fontSize = 12.sp)
                Button(enabled = !vm.busy && vm.selectedApkUri != null, onClick = {
                    vm.selectedApkUri?.let { uri ->
                        vm.features.prepare("ABRIR APK SELECCIONADA\nURI exacta: $uri\nAndroid pedirá su propia confirmación para ver/instalar. Sakura no verifica seguridad, firma ni compatibilidad; no es instalación silenciosa. La URI puede caducar al reiniciar: vuelve a analizar la APK si hace falta.",false) {
                            withContext(Dispatchers.Main) {
                                context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                            "Android aceptó abrir la APK; Sakura no ha instalado ni verificado nada."
                        }
                    }
                }) { Text("Abrir APK seleccionada") }
                Button(enabled = !vm.busy && vm.selectedApkUri != null, onClick = {
                    vm.selectedApkUri?.let { uri ->
                        vm.features.prepare("INSTALAR APK SELECCIONADA\nURI exacta: $uri\nAndroid mostrará su propia pantalla de instalación y pedirá confirmación. Sakura no verifica seguridad, permisos ni firma; NO es instalación silenciosa. Puede pedir permiso de «instalar apps desconocidas» que tú debes conceder en Ajustes.",false) {
                            withContext(Dispatchers.Main) {
                                context.startActivity(Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri,"application/vnd.android.package-archive")
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                            }
                            "Solicitud de instalación entregada a Android; resultado NO verificado por Sakura."
                        }
                    }
                }) { Text("Instalar APK seleccionada") }
                Button(enabled = !vm.busy, onClick = {
                    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    apps = context.packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
                        .filter { it.activityInfo.exported }.map { LaunchableApp(it.loadLabel(context.packageManager).toString(), it.activityInfo.packageName, it.activityInfo.name) }
                        .distinctBy { it.packageName }.sortedBy { it.label.lowercase() }.take(150)
                    vm.notice("Aplicaciones con actividad de inicio visibles para Sakura (máximo 150).")
                }) { Text("Mostrar aplicaciones que puedo abrir · local") }
            }
        }
        items(apps, key = { it.packageName }) { app ->
            OutlinedButton(onClick = { confirm("Abrir ${app.label} (${app.packageName}). Esa app tiene sus propias conexiones y permisos.", {
                try {
                    context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                        .setComponent(ComponentName(app.packageName, app.activity)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    vm.notice("Se solicitó a Android abrir ${app.label}; no se controla su contenido.")
                } catch (_: Exception) { vm.notice("Android no permitió abrir esta aplicación.") }
            }) }) { Text(app.label) }
        }
        if (vm.toolReport.isNotBlank()) item { SelectionContainer { Text(vm.toolReport, fontFamily = FontFamily.Monospace, fontSize = 12.sp) } }
    }
}

@Composable
private fun GithubPage(vm: SakuraViewModel) {
    var owner by remember { mutableStateOf("Hisoka111373") }
    var repo by remember { mutableStateOf("sakura-agent") }
    var branch by remember { mutableStateOf("main") }
    var path by remember { mutableStateOf("README.md") }
    val source = vm.repoFile
    var replacement by remember(source) { mutableStateOf(source?.text ?: "") }
    var commit by remember { mutableStateOf("Sakura: cambio revisado") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Info("GitHub requiere Internet. Leer no escribe. Para repositorios privados y commits, configura un token limitado en Privacidad. Los cambios se envían solo tras revisar y confirmar el contenido completo; usa una rama de trabajo, no main, si quieres aislarlos.")
        Field("Propietario", owner, { owner = it }, !vm.busy)
        Field("Repositorio", repo, { repo = it }, !vm.busy)
        Field("Rama existente", branch, { branch = it }, !vm.busy)
        GithubExtras(vm,owner,repo,branch,path)
        Field("Ruta de archivo", path, { path = it }, !vm.busy)
        Button(enabled = !vm.busy && vm.internetAllowed, onClick = { vm.readTree(owner, repo, branch) }) { Text("Listar archivos · Internet") }
        Button(enabled = !vm.busy && vm.internetAllowed, onClick = { vm.readRepo(owner, repo, branch, path) }) { Text("Leer archivo · Internet") }
        if (vm.githubReport.isNotBlank()) SelectionContainer { Text(vm.githubReport, fontSize = 12.sp, fontFamily = FontFamily.Monospace) }
        if (source != null) {
            Text("Leído: ${source.owner}/${source.repo} @ ${source.branch}\n${source.path}", color = Aqua)
            TextButton(enabled = !vm.busy, onClick = vm::useRepoInChat) { Text("Llevar al borrador para pedir sugerencias locales") }
            OutlinedTextField(value = replacement, onValueChange = { replacement = it }, enabled = !vm.busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 400.dp), label = { Text("Contenido propuesto (editable)") },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
            Field("Mensaje del commit", commit, { commit = it.take(200) }, !vm.busy)
            Button(enabled = !vm.busy && vm.internetAllowed && vm.hasToken && replacement != source.text,
                onClick = { vm.prepareEdit(replacement, commit) }) { Text("Revisar antes de escribir…") }
            OutlinedButton(enabled = !vm.busy && vm.internetAllowed && vm.hasToken,onClick = { vm.features.prepareDeleteFile(source,commit) }) { Text("Revisar borrado de este archivo…") }
        }
    }
}

@Composable
private fun PrivacyPage(vm: SakuraViewModel, confirm: (String,()->Unit)->Unit, onInternet: (Boolean) -> Unit, onExportPdf: () -> Unit) {
    var token by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Info("LOCAL: chat y planificación GGUF, recuerdos cifrados, lectura de código y análisis de APK. RED: GitHub, descargas, APIs de mensajes, fal.ai y voz si la requiere. Crear en nube envía únicamente el prompt que revisas, no el chat ni los recuerdos. Compartir con otras apps usa sus propios permisos y conexiones.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Autorizar funciones con Internet", Modifier.weight(1f))
            Switch(checked = vm.internetAllowed, enabled = !vm.busy || vm.internetAllowed, onCheckedChange = onInternet)
        }
        Text("Desactivado al iniciar cada sesión. Este interruptor controla las operaciones de Sakura, no es un firewall para Android ni para las apps abiertas.", fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Piloto automático (solo lecturas locales)", Modifier.weight(1f))
            Switch(checked = vm.autopilot, enabled = !vm.busy, onCheckedChange = { enabled ->
                if (enabled) confirm("Activar piloto automático: Sakura ejecutará sin diálogo únicamente acciones de bajo riesgo ya conocidas (listar modelos, leer archivos/carpetas y leer GitHub). Nunca escribirá, enviará mensajes, instalará APK, abrirá enlaces ni usará servicios de pago sin tu confirmación expresa.") { vm.updateAutopilot(true) }
                else vm.updateAutopilot(false)
            })
        }
        Text("Acciones desconocidas o medianas siguen pidiendo revisión. Puedes desactivar el modo aquí en cualquier momento.", fontSize = 12.sp)
        Text("Voz, mascota y modelo", color = Pink, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cargar modelo inicial al iniciar", Modifier.weight(1f))
            Switch(checked = vm.autoLoadStarter, enabled = !vm.busy, onCheckedChange = vm::updateAutoLoadStarter)
        }
        Row {
            TextButton(onClick = vm::speakGreeting) { Text("Probar voz de Sakura") }
            TextButton(onClick = { vm.page = "Modelos" }) { Text("Centro de modelos") }
        }
        Text("Aprendizaje y personalidad", color = Pink, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            AgentPolicy.levels.forEach { level ->
                FilterChip(selected = vm.level == level, enabled = !vm.busy, onClick = { vm.preferences(level, vm.humor) }, label = { Text(level) }, modifier = Modifier.padding(end = 5.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Humor suave", Modifier.weight(1f))
            Switch(checked = vm.humor, enabled = !vm.busy, onCheckedChange = { vm.preferences(vm.level, it) })
        }
        Text("Adaptar explicaciones no reentrena el modelo. La voz usa un motor español instalado en Android, con ritmo y tono de Sakura; no incluye una voz clonada.", fontSize = 12.sp)
        Text("Mascota y voz",color=Pink,fontWeight=FontWeight.Bold)
        Row(verticalAlignment=Alignment.CenterVertically) { Text("Tono kawaii suave",Modifier.weight(1f)); Switch(vm.kawaii,{vm.mascotPreferences(it,vm.mascotMotion,vm.autoVoice)},enabled=!vm.busy) }
        Row(verticalAlignment=Alignment.CenterVertically) { Text("Movimiento de la mascota",Modifier.weight(1f)); Switch(vm.mascotMotion,{vm.mascotPreferences(vm.kawaii,it,vm.autoVoice)},enabled=!vm.busy) }
        Row(verticalAlignment=Alignment.CenterVertically) { Text("Leer respuestas automáticamente",Modifier.weight(1f)); Switch(vm.autoVoice,{ enabled ->
            if(enabled) confirm("Activar lectura automática de respuestas completas con una voz española LOCAL instalada. Puede oírla quien esté cerca. Solo mientras Sakura está en primer plano. No activa micrófono ni envía texto a una voz en nube; si no hay voz local, muestra aviso. Silencio y segundo plano detienen la voz.") { vm.mascotPreferences(vm.kawaii,vm.mascotMotion,true) }
            else vm.mascotPreferences(vm.kawaii,vm.mascotMotion,false)
        },enabled=!vm.busy) }
        Text("Sakura tiene ojos que parpadean y miran, boca que se mueve al hablar y manos que saludan; ahora también corazón, sueño, giro y celebración con pétalos. Es animación vectorial offline, no Live2D ni sincronización fonética real. Puedes desactivarla para ahorrar recursos.",fontSize=12.sp)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton(enabled = !vm.busy, onClick = onExportPdf) { Text("Exportar chat a PDF") }
            TextButton(enabled = !vm.busy && vm.attachedImageUris.isNotEmpty() && "gemini_key" in vm.features.configured,
                onClick = { vm.describeAttachedImage("Describe la imagen y transcribe el texto visible, si lo hay.") }) { Text("Entender imagen (Gemini)") }
        }
        Text("El PDF se escribe solo en la ubicación que eliges. La visión usa tu clave Gemini y pide confirmación antes de enviar cualquier imagen.", fontSize = 12.sp)
        Text("Credencial de GitHub", color = Pink, fontWeight = FontWeight.Bold)
        Text("${if (vm.hasToken) "Hay un token guardado y cifrado." else "No hay token guardado."} Usa un fine-grained token limitado al repositorio: Contents: read para leer o write para commits. No pegues tokens en el chat.", fontSize = 12.sp)
        OutlinedTextField(value = token, onValueChange = { token = it.take(512) }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth(),
            label = { Text("Token (oculto)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        Row {
            Button(enabled = !vm.busy && token.isNotBlank(), onClick = { vm.saveToken(token); token = "" }) { Text("Guardar cifrado") }
            TextButton(enabled = !vm.busy && vm.hasToken, onClick = { vm.saveToken(""); token = "" }) { Text("Borrar token") }
        }
        Text("El cifrado protege el almacenamiento, no un teléfono comprometido. Desinstalar borra datos privados; los archivos originales importados no se borran. Revocar acceso requiere revocar el token también en GitHub.", fontSize = 12.sp)
        ServiceCredentials(vm)
    }
}

@Composable
internal fun Info(text: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Text(text, Modifier.fillMaxWidth().padding(14.dp), color = Ink.copy(alpha = 0.86f), fontSize = 13.sp)
    }
}

@Composable
internal fun Field(label: String, value: String, change: (String) -> Unit, enabled: Boolean, singleLine: Boolean = true) {
    OutlinedTextField(value = value, onValueChange = change, enabled = enabled, label = { Text(label) },
        modifier = Modifier.fillMaxWidth(), singleLine = singleLine, maxLines = if (singleLine) 1 else 5)
}