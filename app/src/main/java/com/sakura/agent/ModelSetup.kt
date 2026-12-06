package com.sakura.agent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun StarterModelCard(vm: SakuraViewModel, confirm: (String, () -> Unit) -> Unit, compact: Boolean = false) {
    Card(colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("Modelo inicial ligero de Sakura", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("Qwen2.5 0.5B Instruct · Q4_K_M · ≈491 MB · Apache 2.0", fontSize = 12.sp)
            Text("El más pequeño para que el chat responda antes y con menos RAM. El 1.5B sigue disponible en Centro de modelos.", fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = vm.autoDownloadFast, onCheckedChange = { vm.updateAutoDownloadFast(it) }, enabled = !vm.busy)
                Text("Descargar también Qwen2.5 Coder 0.5B (+491 MB) para programar", fontSize = 12.sp)
            }
            Text(
                "No viaja dentro de la APK. Se descarga una vez, se verifica con SHA-256 y se copia al almacenamiento privado. Después puede conversar sin Internet.",
                fontSize = 12.sp
            )
            when {
                vm.starterDownloading -> {
                    LinearProgressIndicator(progress = { vm.starterFraction }, modifier = Modifier.fillMaxWidth())
                    Text(vm.starterProgress, fontSize = 12.sp)
                    OutlinedButton(onClick = vm::cancelStarter) { Text("Cancelar descarga") }
                }
                vm.starterReady && vm.loadedModel == null -> {
                    Text("Descargado y verificado. Aún no está en RAM.", fontSize = 12.sp)
                    Button(enabled = !vm.busy, onClick = {
                        confirm("Cargar ${StarterModel.entry.title}. Se liberará el modelo anterior y se borrará el chat abierto al completar la carga.", vm::downloadOrLoadStarter)
                    }) { Text("Cargar modelo") }
                }
                vm.starterError.isNotBlank() -> {
                    Text("Error: ${vm.starterError}", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    Button(enabled = !vm.busy, onClick = { confirm("Descargar Qwen2.5 0.5B: ≈491 MB desde Hugging Face, verificar SHA-256 y cargar en CPU. Requiere Internet autorizado; puede consumir datos. Puedes cancelar.",vm::downloadStarter) }) { Text("Reintentar descarga") }
                }
                !vm.starterReady -> {
                    Button(enabled = !vm.busy, onClick = { confirm("Descargar Qwen2.5 0.5B: ≈491 MB desde Hugging Face, verificar SHA-256 y cargar en CPU. Requiere Internet autorizado; puede consumir datos. Puedes cancelar.",vm::downloadStarter) }) { Text("Descargar modelo ahora · ≈491 MB") }
                    Text("Usa Wi-Fi si puedes. La descarga se puede cancelar y no se incluye en la APK.", fontSize = 11.sp)
                }
                else -> Text("Modelo cargado: ${vm.loadedModel?.name ?: "sí"}", fontSize = 12.sp)
            }
            if (!compact) Row {
                TextButton(onClick = { vm.page = "Modelos" }) { Text("Centro de modelos") }
                TextButton(onClick = { vm.page = "Privacidad" }) { Text("Ajustes de descarga") }
            }
        }
    }
}
