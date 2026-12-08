package dev.partykit.r0usis.festasync.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.partykit.r0usis.festasync.PartyViewModel
import dev.partykit.r0usis.festasync.net.avatarFor
import kotlinx.coroutines.delay

// Peças comuns das telas da Forca, da Roleta de categorias e do 2048 — o mesmo visual das
// telas do Contexto (cabeçalho com pill de rodada, linhas de gente com raio 14, ranking).

/** cabeçalho: ← ícone NOME [pill] ........ Sair */
@Composable
fun GameHeader(icon: ImageVector, title: String, pill: String? = null, canLeave: Boolean = false, onLeave: () -> Unit = {}, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("←", color = Festa.textLight, fontSize = 20.sp, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(8.dp))
        Spacer(Modifier.width(4.dp))
        FIcon(icon, 22.dp, Festa.hot)
        Spacer(Modifier.width(8.dp))
        Text(title, fontFamily = Festa.display, fontSize = 24.sp, color = Festa.textLight, maxLines = 1)
        if (pill != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                pill, style = Festa.label.copy(fontSize = 9.sp),
                modifier = Modifier.clip(CircleShape).border(1.dp, Festa.borderMid, CircleShape).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        if (canLeave) {
            Text(
                "Sair", color = Festa.textFaint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onLeave).padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun GameHint(text: String, center: Boolean = false) {
    Text(
        text, color = Festa.textDim, fontSize = 14.sp, lineHeight = 20.sp, textAlign = if (center) TextAlign.Center else TextAlign.Start,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
    )
}

@Composable
fun GamePerson(name: String, selected: Boolean = false, trailing: @Composable () -> Unit = {}, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (selected) Festa.hot.copy(alpha = 0.10f) else Festa.panel)
            .border(1.dp, if (selected) Festa.hot.copy(alpha = 0.45f) else Festa.borderSoft, RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(Festa.panel3), contentAlignment = Alignment.Center) { Text(avatarFor(name), fontSize = 16.sp) }
        Spacer(Modifier.width(10.dp))
        Text(name, color = Festa.textLight, fontSize = 14.sp, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun GameSecondary(text: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp)).background(Festa.panel2)
            .border(1.dp, Festa.borderMid, RoundedCornerShape(12.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Festa.textLight, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
}

fun gameName(vm: PartyViewModel, names: Map<String, String>, id: String?): String =
    names[id] ?: vm.members.find { it.clientId == id }?.name ?: "Alguém"

/** tela "idle": escolhe quem chamar */
@Composable
fun GameInvitePicker(vm: PartyViewModel, emptyText: String, intro: String, onInvite: (List<String>) -> Unit) {
    val others = vm.members.filter { it.clientId != vm.myId }
    if (others.isEmpty()) { GameHint(emptyText); return }
    var picked by remember { mutableStateOf(setOf<String>()) }
    GameHint(intro)
    others.forEach { m ->
        val on = m.clientId in picked
        GamePerson(m.name, selected = on, trailing = { Text(if (on) "✅" else "⬜", fontSize = 18.sp) }) {
            picked = if (on) picked - m.clientId else picked + m.clientId
        }
    }
    Spacer(Modifier.height(12.dp))
    HotButton("Convidar pra jogar", Modifier.height(50.dp), enabled = picked.isNotEmpty(), fill = true) { onInvite(picked.toList()) }
}

/** tela "inviting": aceitar/recusar (convidado), quem topou + Iniciar/Cancelar (anfitrião) */
@Composable
fun GameInviteStatus(
    vm: PartyViewModel, emoji: String, gameTitle: String,
    hostId: String?, invitedIds: List<String>, acceptedIds: List<String>, names: Map<String, String>,
    onRespond: (Boolean) -> Unit, onBegin: () -> Unit, onCancel: () -> Unit,
) {
    val me = vm.myId
    val host = gameName(vm, names, hostId)
    if (me in invitedIds) {
        GameHint("$emoji $host te chamou pra jogar $gameTitle!")
        HotButton("Aceitar", Modifier.height(50.dp), fill = true) { onRespond(true) }
        Spacer(Modifier.height(8.dp))
        GameSecondary("Recusar") { onRespond(false) }
        return
    }
    val amHost = hostId == me
    if (!amHost && me !in acceptedIds) { GameHint("$emoji $host está organizando uma partida de $gameTitle."); return }
    GameHint(if (amHost) "Convite enviado — assim que tiver gente suficiente, toca em Iniciar." else "Você topou! Esperando $host iniciar o jogo...")
    (acceptedIds + invitedIds).forEach { id ->
        val ok = id in acceptedIds
        GamePerson(gameName(vm, names, id), selected = ok, trailing = {
            Text(if (ok) "✅ topou" else "⏳ esperando", style = Festa.label.copy(color = if (ok) Festa.hot else Festa.textFaint, fontSize = 9.sp))
        })
    }
    if (amHost) {
        Spacer(Modifier.height(12.dp))
        HotButton("Iniciar jogo", Modifier.height(50.dp), enabled = acceptedIds.size >= 2, fill = true, onClick = onBegin)
        Spacer(Modifier.height(8.dp))
        GameSecondary("Cancelar convite", onCancel)
    }
}

/** ranking final (1º com troféu e destaque âmbar) */
@Composable
fun GameRanking(vm: PartyViewModel, scores: Map<String, Int>, names: Map<String, String>) {
    scores.entries.sortedByDescending { it.value }.forEachIndexed { i, (id, pts) ->
        Row(
            Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(if (i == 0) Festa.amber.copy(alpha = 0.12f) else Festa.panel)
                .border(1.dp, if (i == 0) Festa.amber.copy(alpha = 0.4f) else Festa.borderSoft, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${i + 1}º", fontFamily = Festa.mono, color = Festa.amber, fontSize = 13.sp, modifier = Modifier.width(30.dp))
            Text(if (i == 0) "🏆" else avatarFor(gameName(vm, names, id)), fontSize = 18.sp)
            Spacer(Modifier.width(10.dp))
            Text(if (id == vm.myId) "você" else gameName(vm, names, id), color = Festa.textLight, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text("$pts pts", fontFamily = Festa.mono, color = Festa.hot, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

/** relógio que anda sozinho (a cada 250ms) enquanto `running` */
@Composable
fun rememberNow(key: Any?, running: Boolean = true): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(key, running) {
        now = System.currentTimeMillis()
        while (running) { delay(250); now = System.currentTimeMillis() }
    }
    return now
}

/** cronômetro em anel (design 2c): 74dp, arco rosa = tempo que falta, número âmbar no meio */
@Composable
fun TimerRing(secondsLeft: Int, fraction: Float, modifier: Modifier = Modifier) {
    Box(modifier.size(74.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(74.dp)) {
            val stroke = 7.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(Color.White.copy(alpha = 0.09f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(Festa.hot, -90f, 360f * fraction.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize, style = Stroke(stroke))
        }
        Column(Modifier.size(60.dp).clip(CircleShape).background(Festa.panel), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
            Text("$secondsLeft", fontFamily = Festa.mono, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = if (secondsLeft <= 0) Festa.danger else Festa.amber)
            Text("SEG", style = Festa.label.copy(fontSize = 8.sp))
        }
    }
}
