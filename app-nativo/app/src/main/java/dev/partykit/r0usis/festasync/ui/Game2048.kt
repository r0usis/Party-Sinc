package dev.partykit.r0usis.festasync.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.partykit.r0usis.festasync.PartyViewModel
import dev.partykit.r0usis.festasync.T2048
import kotlin.math.abs

// 2048 — jogo solo (só no aparelho, sem sala nem servidor), igual o do site. Arrasta o
// tabuleiro pra juntar os números; o recorde fica salvo no aparelho. A partida fica no
// PartyViewModel, então trocar de aba não perde o jogo.

// as mesmas cores do T2048_COLORS do site
private val TILE_COLORS = mapOf(
    2 to Color(0xFF3A2350), 4 to Color(0xFF4A2A63), 8 to Color(0xFF6A2F6E), 16 to Color(0xFF8A3374),
    32 to Color(0xFFAA3878), 64 to Color(0xFFCC3D7C), 128 to Color(0xFFE0507A), 256 to Color(0xFFE97A63),
    512 to Color(0xFFF0A03F), 1024 to Color(0xFFF7C93F), 2048 to Color(0xFFFFE066),
)

@Composable
fun Game2048Screen(vm: PartyViewModel, onClose: () -> Unit) {
    // primeira vez que abre: começa uma partida
    LaunchedEffect(Unit) { if (vm.t2048Board.all { it == 0 }) vm.t2048NewGame() }
    Column(Modifier.fillMaxSize()) {
        GameHeader(FestaIcons.grid, "2048", onClose = onClose)
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ScoreBox("PONTOS", vm.t2048Score, Modifier.weight(1f))
                ScoreBox("RECORDE", vm.t2048Best, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            when {
                vm.t2048Over -> Banner("💀 Sem mais jogadas — tenta de novo!", Festa.danger)
                vm.t2048Won -> Banner("🎉 Você chegou no 2048! Pode continuar jogando pra pontuar mais.", Festa.amber)
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Board(vm)
            }
            Spacer(Modifier.height(12.dp))
            GameSecondary("🔄 Novo jogo") { vm.t2048NewGame() }
            Text(
                "Arraste pra cima, baixo ou pros lados. Junte os números até chegar no 2048!",
                color = Festa.textFaint, fontSize = 12.5.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 16.dp),
            )
        }
    }
}

@Composable
private fun ScoreBox(label: String, value: Int, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(Festa.panel2).border(1.dp, Festa.borderSoft, RoundedCornerShape(14.dp))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = Festa.label.copy(fontSize = 9.sp))
        Text("$value", fontFamily = Festa.mono, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Festa.textLight)
    }
}

@Composable
private fun Banner(text: String, tone: Color) {
    Text(
        text, color = tone, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        modifier = Modifier.padding(bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(tone.copy(alpha = 0.10f)).border(1.dp, tone.copy(alpha = 0.4f), RoundedCornerShape(12.dp)).padding(12.dp),
    )
}

/** tabuleiro (raio 14, casas raio 8); o arrasto decide a direção pelo eixo que andou mais */
@Composable
private fun Board(vm: PartyViewModel) {
    val board = vm.t2048Board
    Column(
        Modifier.aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(Festa.panel)
            .border(1.dp, Festa.borderSoft, RoundedCornerShape(14.dp)).padding(8.dp)
            .pointerInput(Unit) {
                val minSwipe = 24.dp.toPx()
                var total = Offset.Zero
                detectDragGestures(
                    onDragStart = { total = Offset.Zero },
                    onDragEnd = {
                        val (dx, dy) = total.x to total.y
                        if (maxOf(abs(dx), abs(dy)) >= minSwipe) {
                            vm.t2048Move(
                                if (abs(dx) > abs(dy)) (if (dx > 0) T2048.Dir.Right else T2048.Dir.Left)
                                else (if (dy > 0) T2048.Dir.Down else T2048.Dir.Up),
                            )
                        }
                    },
                ) { change, drag -> change.consume(); total += drag }
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (r in 0 until T2048.SIZE) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (c in 0 until T2048.SIZE) {
                    val i = r * T2048.SIZE + c
                    Tile(board[i], isNew = i == vm.t2048Spawn, moveKey = vm.t2048Moves, Modifier.weight(1f).fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun Tile(value: Int, isNew: Boolean, moveKey: Int, modifier: Modifier) {
    // a peça que acabou de nascer "estoura" (igual o t2048-pop de .18s do site)
    val pop = remember { Animatable(1f) }
    LaunchedEffect(moveKey) {
        if (isNew) { pop.snapTo(0.6f); pop.animateTo(1f, tween(180)) } else pop.snapTo(1f)
    }
    Box(
        modifier.scale(if (value != 0) pop.value else 1f).clip(RoundedCornerShape(8.dp))
            .background(if (value == 0) Color.White.copy(alpha = 0.04f) else TILE_COLORS[value] ?: TILE_COLORS.getValue(2048)),
        contentAlignment = Alignment.Center,
    ) {
        if (value != 0) {
            Text(
                "$value", fontFamily = Festa.mono, fontWeight = FontWeight.Bold,
                fontSize = when { value >= 1024 -> 17.sp; value >= 128 -> 20.sp; else -> 24.sp },
                color = if (value <= 4) Festa.textLight else Festa.onHot, maxLines = 1,
            )
        }
    }
}
