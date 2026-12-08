package com.sakura.agent

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Offline avatar with a vector Sakura (blink, gaze, mouth and hands). Paused off-screen or when disabled. */
@Composable
internal fun AnimatedMascot(size: Dp, motion: Boolean, thinking: Boolean, speaking: Boolean) {
    val event = LocalCompanionEvent.current
    val sequence = LocalCompanionSequence.current
    val gesture = remember { Animatable(0f) }
    var playedSequence by remember { mutableStateOf(sequence) }
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var resumed by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycle) {
        val observer=LifecycleEventObserver { _,_ -> resumed=lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        lifecycle.addObserver(observer); onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(sequence, motion, resumed) {
        gesture.snapTo(0f)
        val fresh = sequence != playedSequence
        playedSequence = sequence
        if(fresh && motion && resumed && event in listOf("Saludo", "Saltito", "Lista", "Buscando", "Leyendo",
            "Corazón", "Dormir", "Celebrar", "Girar")) {
            gesture.animateTo(1f,tween(1200,easing=LinearEasing))
            gesture.snapTo(0f)
        }
    }
    val values=if(motion && resumed) {
        val transition=rememberInfiniteTransition(label="Sakura companion")
        val bob by transition.animateFloat(-2f,2f,infiniteRepeatable(tween(2400,easing=FastOutSlowInEasing),RepeatMode.Reverse),label="breathing")
        val tilt by transition.animateFloat(-2f,if(thinking) 4f else 2f,infiniteRepeatable(tween(if(thinking) 900 else 2800),RepeatMode.Reverse),label="sway")
        val scale by transition.animateFloat(1f,if(speaking) 1.075f else 1.025f,infiniteRepeatable(tween(if(speaking) 320 else 2400),RepeatMode.Reverse),label="voice pulse")
        Triple(bob,tilt,scale)
    } else Triple(0f,0f,1f)
    val wave = kotlin.math.sin(gesture.value * kotlin.math.PI.toFloat() * 6f)
    val hop = if(event == "Saltito" || event == "Lista" || event == "Celebrar") -kotlin.math.abs(wave) * 12f else 0f
    val greetingTilt = if(event == "Saludo" || event == "Girar") wave * 13f else wave * 3f
    val squash = if(event == "Saltito" || event == "Lista" || event == "Celebrar") kotlin.math.abs(wave) * 0.06f else 0f
    val density=LocalDensity.current.density
    Box(Modifier.size(size).graphicsLayer {
        translationY=(values.first+hop)*density
        translationX=wave*3f*density
        rotationZ=values.second+greetingTilt
        scaleX=values.third-squash
        scaleY=values.third+squash
    }.clip(CircleShape)) {
        if (motion && resumed) {
            SakuraLiveMascot(size, true, thinking || event == "Pensando", speaking, event)
        } else {
            Image(painterResource(R.drawable.sakura_avatar),"Sakura: ${if(speaking) "hablando" else if(thinking) "pensando" else "contigo"}",
                Modifier.matchParentSize(), contentScale=ContentScale.Crop)
        }
    }
}

@Composable
internal fun EngineSelector(vm: SakuraViewModel) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        FilterChip(vm.skills.config.provider=="Local",{vm.skills.selectEngine(true)},enabled=!vm.busy,label={Text("Local · GGUF")})
        FilterChip(vm.skills.config.provider!="Local",{vm.skills.selectEngine(false)},enabled=!vm.busy,label={Text("En línea · ${vm.skills.onlineConfig.provider}")})
        TextButton(enabled=!vm.busy,onClick={vm.page="APIs"}) { Text("Configurar") }
    }
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        Text("Bajo: ágil · Alto: detallado")
        ThinkingPolicy.levels.forEach { effort -> FilterChip(vm.skills.config.effort==effort,{vm.skills.effort(effort)},enabled=!vm.busy,label={Text(effort)}) }
    }
}

@Composable
internal fun CompanionCard(vm: SakuraViewModel, speaking: Boolean, greet: () -> Unit) {
    Card { Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        AnimatedMascot(60.dp,vm.mascotMotion,vm.generating,speaking)
        Column(Modifier.weight(1f)) {
            Text(vm.companionPhrase,style=MaterialTheme.typography.titleSmall)
            Text(if(vm.generating) "${vm.generatedTokens} tokens · puedes detener" else "Tu compañera para aprender y crear",style=MaterialTheme.typography.bodySmall)
        }
        Column {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                TextButton(enabled=!vm.busy,onClick=greet) { Text("Saludar") }
                TextButton(enabled=!vm.busy,onClick=vm::playfulCompanion) { Text("Saltito") }
                TextButton(enabled=!vm.busy,onClick={vm.companionGesture("Corazón")}) { Text("Corazón") }
                TextButton(enabled=!vm.busy,onClick={vm.companionGesture("Dormir")}) { Text("Dormir") }
                TextButton(enabled=!vm.busy,onClick={vm.companionGesture("Celebrar")}) { Text("Celebrar") }
                TextButton(enabled=!vm.busy,onClick={vm.companionGesture("Girar")}) { Text("Girar") }
            }
        }
    } }
}
internal val LocalMascotMotion = compositionLocalOf { true }
internal val LocalMascotSpeaking = compositionLocalOf { false }
internal val LocalCompanionEvent = compositionLocalOf { "Saludo" }
internal val LocalCompanionSequence = compositionLocalOf { 0L }

@Composable
internal fun mascotMotionActive(): Boolean {
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var resumed by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycle) {
        val observer=LifecycleEventObserver { _,_ -> resumed=lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        lifecycle.addObserver(observer); onDispose { lifecycle.removeObserver(observer) }
    }
    return LocalMascotMotion.current && resumed
}

/** Visible "thinking" feedback while the local model prepares context, before the first token streams in. */
@Composable
internal fun ThinkingBubble(status: String) {
    val transition = rememberInfiniteTransition(label = "thinking dots")
    val phase by transition.animateFloat(0f, 3f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "dots")
    val dots = ".".repeat(phase.toInt() + 1)
    Card {
        Column(Modifier.padding(12.dp)) {
            Text("Sakura está pensando$dots", style = MaterialTheme.typography.titleSmall)
            Text(status.take(90), style = MaterialTheme.typography.bodySmall)
        }
    }
}
