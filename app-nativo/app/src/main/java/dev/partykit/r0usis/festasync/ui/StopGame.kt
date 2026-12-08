package dev.partykit.r0usis.festasync.ui

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.partykit.r0usis.festasync.PartyViewModel
import dev.partykit.r0usis.festasync.net.StopGame
import dev.partykit.r0usis.festasync.net.avatarFor

// Roleta de categorias (Stop/Adedanha) — mesmas telas do site (renderStop*Screen em
// public/index.html). A galera combina um tema (campo livre), quem tem a vez sorteia uma
// letra, e todo mundo tem 30s pra FALAR uma palavra do tema com aquela letra (pelo chat de
// voz — ninguém digita resposta). O cronômetro é do servidor: estourou, ele passa a vez.

private const val STOP_ROUND_SECONDS = 30 // bate com STOP_ROUND_SECONDS do servidor
private val ALPHABET = ('A'..'Z').map { it.toString() }

@Composable
fun StopGameScreen(vm: PartyViewModel, onClose: () -> Unit) {
    val g = vm.state?.stopGame ?: StopGame()
    val me = vm.myId
    Column(Modifier.fillMaxSize().imePadding()) {
        GameHeader(
            FestaIcons.wheel, "CATEGORIAS",
            pill = if (g.phase == "playing") "LETRA ${g.usedLetters.size}/${ALPHABET.size}" else null,
            canLeave = g.phase != "idle" && (me in g.acceptedIds || me in g.invitedIds),
            onLeave = { vm.stopLeave() }, onClose = onClose,
        )
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)) {
            when (g.phase) {
                "inviting" -> GameInviteStatus(
                    vm, "🎰", "Stop", g.hostId, g.invitedIds, g.acceptedIds, g.names,
                    onRespond = vm::stopRespond, onBegin = vm::stopBegin, onCancel = vm::stopCancel,
                )
                "playing" -> StopPlaying(vm, g)
                "finished" -> {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Festa.panel)
                            .border(1.dp, Festa.hot.copy(alpha = 0.35f), RoundedCornerShape(18.dp)).padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("🎉", fontSize = 36.sp)
                        Text("FIM DE JOGO!", fontFamily = Festa.display, fontSize = 32.sp, color = Festa.hot)
                        if (g.usedLetters.size >= ALPHABET.size) Text("Passaram por todas as 26 letras.", color = Festa.textDim, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    HotButton("Fechar", Modifier.height(50.dp), fill = true) {
                        if (me == g.hostId || vm.members.none { it.clientId == g.hostId }) vm.stopCancel()
                        onClose()
                    }
                }
                else -> GameInvitePicker(
                    vm, "Chama mais gente pra sala antes de convidar pra jogar Stop 🎰",
                    "Escolhe quem você quer chamar — a ordem de quem sorteia a letra é decidida na hora, e todo mundo joga contra o mesmo cronômetro de 30s!",
                    onInvite = vm::stopInvite,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StopPlaying(vm: PartyViewModel, g: StopGame) {
    val me = vm.myId
    if (me !in g.order) {
        GameHint("🎰 Tem uma partida de Stop rolando entre ${g.order.joinToString(", ") { gameName(vm, g.names, it) }}.")
        return
    }
    val amPicker = g.currentPickerId == me
    ThemeField(vm, g.theme)
    Spacer(Modifier.height(12.dp))
    // de quem é a vez
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (amPicker) Festa.hot.copy(alpha = 0.10f) else Festa.panel)
            .border(1.dp, if (amPicker) Festa.hot.copy(alpha = 0.45f) else Festa.borderSoft, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (amPicker) "🫵" else avatarFor(g.currentPickerName ?: "?"), fontSize = 18.sp)
        Spacer(Modifier.size(10.dp))
        Text(
            if (amPicker) "Sua vez de sortear a letra!" else "Vez de ${g.currentPickerName ?: "alguém"}",
            color = Festa.textLight, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        )
    }
    Spacer(Modifier.height(14.dp))
    val letter = g.currentLetter
    if (letter != null) ActiveLetter(vm, g, letter, amPicker) else LetterGrid(vm, g, amPicker)
}

/** o tema é livre: manda pro servidor quando a pessoa sai do campo (ou toca em OK), não a cada letra */
@Composable
private fun ThemeField(vm: PartyViewModel, theme: String) {
    var text by remember(theme) { mutableStateOf(theme) }
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    fun commit() { if (text.trim() != theme) vm.stopSetTheme(text) }
    Text("TEMA DA RODADA", style = Festa.label.copy(fontSize = 9.sp), modifier = Modifier.padding(bottom = 6.dp))
    Box(
        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF07040A))
            .border(1.dp, if (focused) Festa.hot.copy(alpha = 0.6f) else Festa.borderMid, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (text.isEmpty()) Text("Qual o tema? (frutas, países, nomes...)", color = Festa.textGhost, fontSize = 15.sp)
        BasicTextField(
            value = text, onValueChange = { text = it.take(60) }, singleLine = true,
            textStyle = TextStyle(color = Festa.amber, fontSize = 15.sp, fontWeight = FontWeight.SemiBold), cursorBrush = SolidColor(Festa.hot),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.Sentences),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.fillMaxWidth().onFocusChanged {
                if (focused && !it.isFocused) commit()
                focused = it.isFocused
            },
        )
    }
}

@Composable
private fun LetterGrid(vm: PartyViewModel, g: StopGame, amPicker: Boolean) {
    GameHint(
        when {
            amPicker && g.theme.isBlank() -> "Combinem um tema aí em cima ☝️ e escolhe uma letra — são 30 segundos pra falar uma palavra do tema com ela."
            amPicker -> "Escolhe uma letra — são 30 segundos pra falar uma palavra do tema com ela."
            g.theme.isBlank() -> "Combinem um tema aí em cima ☝️ — ${g.currentPickerName ?: "quem tem a vez"} vai sortear a letra."
            else -> "Esperando ${g.currentPickerName ?: "quem tem a vez"} escolher a letra..."
        },
    )
    ALPHABET.chunked(7).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { l ->
                val used = l in g.usedLetters
                val enabled = amPicker && !used
                val shape = RoundedCornerShape(10.dp)
                Box(
                    Modifier.weight(1f).height(44.dp).clip(shape)
                        .background(if (used) Color.White.copy(alpha = 0.02f) else Festa.panel2)
                        .border(1.dp, if (enabled) Festa.hot.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.06f), shape)
                        .clickable(enabled = enabled) { vm.stopPickLetter(l) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        l, fontFamily = Festa.display, fontSize = 22.sp,
                        color = when { used -> Color(0xFF453A52); enabled -> Festa.textLight; else -> Festa.textFaint },
                    )
                }
            }
            repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun ActiveLetter(vm: PartyViewModel, g: StopGame, letter: String, amPicker: Boolean) {
    val now = rememberNow(g.roundStartedAt)
    val elapsed = g.roundStartedAt?.let { (now - it) / 1000f } ?: 0f
    val left = (STOP_ROUND_SECONDS - elapsed).coerceAtLeast(0f)
    // bipe curtinho quando o tempo acaba (uma vez por letra) — o servidor passa a vez sozinho
    // (abriu a tela com o tempo já esgotado = não bipa)
    var beeped by remember(g.roundStartedAt) { mutableStateOf(left <= 0f) }
    LaunchedEffect(left <= 0f) {
        if (left <= 0f && !beeped) {
            beeped = true
            try {
                val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 60)
                tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 450)
                kotlinx.coroutines.delay(600)
                tone.release()
            } catch (_: Exception) { /* som é só um bônus */ }
        }
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Festa.panel)
            .border(1.dp, Festa.hot.copy(alpha = 0.35f), RoundedCornerShape(18.dp)).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (g.theme.isNotBlank()) {
            Text("TEMA", style = Festa.label.copy(fontSize = 9.sp))
            Text(g.theme, color = Festa.amber, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
        Text(letter, fontFamily = Festa.display, fontSize = 88.sp, color = Festa.hot, lineHeight = 92.sp)
        TimerRing(kotlin.math.ceil(left).toInt(), left / STOP_ROUND_SECONDS)
        Spacer(Modifier.height(10.dp))
        Text(
            if (left <= 0f) "Tempo esgotado! ⏰" else "Fala uma palavra do tema com $letter!",
            color = if (left <= 0f) Festa.danger else Festa.textDim, fontSize = 14.sp, textAlign = TextAlign.Center,
        )
    }
    if (amPicker) {
        Spacer(Modifier.height(12.dp))
        HotButton("Próxima letra ⏭", Modifier.height(50.dp), fill = true) { vm.stopNextLetter() }
    }
    if (g.usedLetters.isNotEmpty()) {
        Text("JÁ SAÍRAM", style = Festa.label.copy(fontSize = 9.sp), modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
        Text(g.usedLetters.joinToString("  "), fontFamily = Festa.mono, fontSize = 13.sp, color = Festa.textFaint)
    }
}
