package dev.partykit.r0usis.festasync.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import dev.partykit.r0usis.festasync.PartyViewModel
import dev.partykit.r0usis.festasync.net.HangmanGame
import dev.partykit.r0usis.festasync.net.avatarFor

// Forca — mesmas telas do site (renderHangman*Screen em public/index.html), com o visual do
// design 2c (cronômetro em anel, bolinhas de erro, teclado 7 colunas, placar na partida).
// Convite → quem tem a vez esconde uma palavra (digitada ou sorteada por tema) → o resto
// chuta letras junto → resultado → próxima vez. 3 voltas; quem manda é o servidor.

private const val HANGMAN_MAX_WRONG = 6 // bate com HANGMAN_MAX_WRONG do servidor
private const val HANGMAN_ROUND_SECONDS = 90 // bate com o timer de 90000ms do servidor
private const val HANGMAN_ROUNDS = 3
private val HANGMAN_WORD = Regex("^[a-zA-ZÀ-ÿ]{3,20}$") // a mesma regra do servidor
private val KEYBOARD = ('a'..'z').map { it.toString() }

// as mesmas chaves de HANGMAN_THEMES do servidor
private val THEMES = listOf(
    "animais" to "🐾 Animais", "comidas" to "🍽️ Comidas", "paises" to "🌎 Países",
    "filmes" to "🎬 Filmes e séries", "profissoes" to "💼 Profissões", "objetos" to "🧰 Objetos",
)

/** a rodada "de verdade" na tela: no resultado, o servidor já avançou a vez — se isso virou
 *  a rodada, o resultado ainda é da anterior */
fun hangmanShownRound(g: HangmanGame): Int =
    (if (g.phase == "roundEnd" && g.turnIndex == 0) g.round - 1 else g.round).coerceIn(1, HANGMAN_ROUNDS)

@Composable
fun HangmanGameScreen(vm: PartyViewModel, onClose: () -> Unit) {
    val g = vm.state?.hangmanGame ?: HangmanGame()
    val me = vm.myId
    Column(Modifier.fillMaxSize().imePadding()) {
        GameHeader(
            FestaIcons.forca, "FORCA",
            pill = if (g.phase in listOf("setting", "playing", "roundEnd")) "RODADA ${hangmanShownRound(g)}/$HANGMAN_ROUNDS" else null,
            canLeave = g.phase != "idle" && (me in g.acceptedIds || me in g.invitedIds),
            onLeave = { vm.hangmanLeave() }, onClose = onClose,
        )
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)) {
            when (g.phase) {
                "inviting" -> GameInviteStatus(
                    vm, "🪢", "Forca", g.hostId, g.invitedIds, g.acceptedIds, g.names,
                    onRespond = vm::hangmanRespond, onBegin = vm::hangmanBegin, onCancel = vm::hangmanCancel,
                )
                "setting" -> HangmanSetting(vm, g)
                "playing" -> HangmanPlaying(vm, g)
                "roundEnd" -> HangmanRoundEnd(g)
                "finished" -> {
                    GameHint("🏆 Fim de jogo! Ranking final:")
                    GameRanking(vm, g.scores, g.names)
                    Spacer(Modifier.height(12.dp))
                    // quem organizou zera pra todo mundo; os outros só fecham — a não ser que o
                    // anfitrião já tenha saído da sala (aí qualquer um destrava, igual o site)
                    HotButton("Fechar", Modifier.height(50.dp), fill = true) {
                        if (me == g.hostId || vm.members.none { it.clientId == g.hostId }) vm.hangmanCancel()
                        onClose()
                    }
                }
                else -> GameInvitePicker(
                    vm, "Chama mais gente pra sala antes de convidar pra jogar Forca 🪢",
                    "Escolhe quem você quer chamar — um de cada vez esconde uma palavra secreta, e o resto da galera tenta adivinhar as letras juntos!",
                    onInvite = vm::hangmanInvite,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------------- escolhendo a palavra ----------------

@Composable
private fun HangmanSetting(vm: PartyViewModel, g: HangmanGame) {
    if (g.currentSetterId != vm.myId) {
        Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(avatarFor(g.currentSetterName ?: "?"), fontSize = 40.sp)
            Spacer(Modifier.height(10.dp))
            GameHint("${g.currentSetterName ?: "Alguém"} está escolhendo uma palavra secreta...", center = true)
        }
        return
    }
    // digitar a própria palavra OU deixar o app sortear por tema — só local, volta pro
    // "digitar" a cada vez nova (igual o site)
    var byTheme by remember(g.round, g.turnIndex) { mutableStateOf(false) }
    if (byTheme) {
        GameHint("Sua vez! Escolhe um tema e o app sorteia a palavra pra você:")
        THEMES.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (key, label) ->
                    Box(
                        Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(14.dp)).background(Festa.panel2)
                            .border(1.dp, Festa.borderMid, RoundedCornerShape(14.dp)).clickable { vm.hangmanPickTheme(key) },
                        contentAlignment = Alignment.Center,
                    ) { Text(label, color = Festa.textLight, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
        LinkText("← prefiro digitar minha própria palavra") { byTheme = false }
        return
    }
    var word by remember(g.round, g.turnIndex) { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun submit() {
        val w = word.trim()
        if (!HANGMAN_WORD.matches(w)) { error = "A palavra precisa ter só letras, de 3 a 20 caracteres 🔤"; return }
        vm.hangmanSetWord(w)
    }
    GameHint("Sua vez! Escolhe uma palavra secreta pra galera adivinhar:")
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF07040A))
            .border(1.dp, Festa.hot.copy(alpha = 0.6f), RoundedCornerShape(14.dp)).padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (word.isEmpty()) Text("palavra secreta...", color = Festa.textGhost, fontSize = 15.sp)
            BasicTextField(
                value = word, onValueChange = { word = it.filter { c -> !c.isWhitespace() }.take(20); error = null }, singleLine = true,
                textStyle = TextStyle(color = Festa.textLight, fontSize = 16.sp, fontFamily = Festa.mono, letterSpacing = 2.sp), cursorBrush = SolidColor(Festa.hot),
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text(
            if (show) "esconder" else "ver", color = Festa.textFaint, fontSize = 12.sp,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { show = !show }.padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
    Text(
        error ?: "Só letras, de 3 a 20 caracteres — ninguém mais vê o que você digitar aqui.",
        color = if (error != null) Festa.danger else Festa.textFaint, fontSize = 12.sp,
        modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
    )
    HotButton("Confirmar palavra", Modifier.height(50.dp), enabled = word.isNotBlank(), fill = true) { submit() }
    LinkText("ou deixa o app sortear por tema →") { byTheme = true }
}

@Composable
private fun LinkText(text: String, onClick: () -> Unit) {
    Text(
        text, color = Festa.textDim, fontSize = 13.sp, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
    )
}

// ---------------- partida ----------------

@Composable
private fun HangmanPlaying(vm: PartyViewModel, g: HangmanGame) {
    val me = vm.myId
    if (me !in g.acceptedIds) {
        GameHint("🪢 Tem uma partida de Forca rolando entre ${g.order.joinToString(", ") { gameName(vm, g.names, it) }}.")
        return
    }
    val amSetter = g.currentSetterId == me
    val wrong = g.wrongLetters.toSet()
    val right = g.guessedLetters.filter { it !in wrong }.toSet()
    val now = rememberNow(g.turnStartedAt)
    val elapsed = g.turnStartedAt?.let { (now - it) / 1000f } ?: 0f
    val left = (HANGMAN_ROUND_SECONDS - elapsed).coerceAtLeast(0f)

    // chips de contexto: de quem é a palavra + tema (quando foi sorteada)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ContextChip("PALAVRA DE", if (amSetter) "você" else g.currentSetterName ?: "Alguém", Festa.textLight, Modifier.weight(1f))
        ContextChip("TEMA", g.wordTheme ?: "livre", if (g.wordTheme != null) Festa.amber else Festa.textFaint, Modifier.weight(1f))
    }
    Spacer(Modifier.height(14.dp))
    // anel + boneco + erros
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
        TimerRing(kotlin.math.ceil(left).toInt(), left / HANGMAN_ROUND_SECONDS)
        HangmanFigure(g.wrongLetters.size)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("ERROS", style = Festa.label.copy(fontSize = 9.sp))
            Spacer(Modifier.height(6.dp))
            (0 until HANGMAN_MAX_WRONG).chunked(3).forEach { row ->
                Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { i ->
                        Box(Modifier.size(12.dp).clip(CircleShape).background(if (i < g.wrongLetters.size) Festa.danger else Color.White.copy(alpha = 0.10f)))
                    }
                }
            }
            Text("${g.wrongLetters.size}/$HANGMAN_MAX_WRONG", fontFamily = Festa.mono, fontSize = 11.sp, color = Festa.textFaint, modifier = Modifier.padding(top = 4.dp))
        }
    }
    Spacer(Modifier.height(18.dp))
    WordBoxes(g.revealedPattern.ifEmpty { List(g.wordLength) { null } })
    Spacer(Modifier.height(18.dp))
    if (amSetter) {
        GameHint("Sua palavra tá sendo adivinhada! Aguarda a galera tentar...", center = true)
    } else {
        KEYBOARD.chunked(7).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { l -> Key(l, right = l in right, wrong = l in wrong, Modifier.weight(1f)) { vm.hangmanGuess(l) } }
                repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Scoreboard(vm, g)
}

@Composable
private fun ContextChip(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Festa.panel2).padding(horizontal = 11.dp, vertical = 9.dp)) {
        Text(label, style = Festa.label.copy(fontSize = 8.5.sp))
        Text(value, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** o boneco (mesmo desenho do SVG do site, viewBox 120×140): a forca sempre, o corpo parte por parte */
@Composable
private fun HangmanFigure(wrong: Int) {
    Canvas(Modifier.width(66.dp).height(78.dp)) {
        val s = size.width / 120f
        fun p(x: Float, y: Float) = Offset(x * s, y * s)
        val frame = 4f * s
        val body = 3f * s
        val c = Festa.textLight
        drawLine(c, p(10f, 132f), p(90f, 132f), frame, StrokeCap.Round)
        drawLine(c, p(30f, 132f), p(30f, 10f), frame, StrokeCap.Round)
        drawLine(c, p(30f, 10f), p(80f, 10f), frame, StrokeCap.Round)
        drawLine(c, p(80f, 10f), p(80f, 24f), frame, StrokeCap.Round)
        if (wrong >= 1) drawCircle(c, 11f * s, p(80f, 35f), style = Stroke(body))
        if (wrong >= 2) drawLine(c, p(80f, 46f), p(80f, 82f), body, StrokeCap.Round)
        if (wrong >= 3) drawLine(c, p(80f, 56f), p(64f, 70f), body, StrokeCap.Round)
        if (wrong >= 4) drawLine(c, p(80f, 56f), p(96f, 70f), body, StrokeCap.Round)
        if (wrong >= 5) drawLine(c, p(80f, 82f), p(66f, 108f), body, StrokeCap.Round)
        if (wrong >= 6) drawLine(c, p(80f, 82f), p(94f, 108f), body, StrokeCap.Round)
    }
}

/** caixas da palavra: 26×34 (encolhem se a palavra for comprida), traço embaixo rosa quando revelada */
@Composable
private fun WordBoxes(pattern: List<String?>) {
    if (pattern.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val gap = 6.dp
        val w = min(26.dp, (maxWidth - gap * (pattern.size - 1)) / pattern.size)
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            pattern.forEach { ch ->
                val line = if (ch != null) Festa.hot else Color.White.copy(alpha = 0.14f)
                Box(
                    Modifier.width(w).height(34.dp).drawBehind {
                        val t = 3.dp.toPx()
                        drawLine(line, Offset(0f, size.height - t / 2), Offset(size.width, size.height - t / 2), t)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (ch != null) Text(ch.uppercase(), fontFamily = Festa.mono, fontWeight = FontWeight.Bold, fontSize = if (w < 20.dp) 14.sp else 18.sp, color = Festa.hot)
                }
            }
        }
    }
}

@Composable
private fun Key(letter: String, right: Boolean, wrong: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    val used = right || wrong
    Box(
        modifier.height(40.dp).clip(shape)
            .then(
                when {
                    right -> Modifier.background(Festa.hotGradient)
                    wrong -> Modifier.background(Festa.danger.copy(alpha = 0.14f)).border(1.dp, Festa.danger.copy(alpha = 0.42f), shape)
                    else -> Modifier.background(Festa.panel2).border(1.dp, Festa.borderMid, shape)
                },
            )
            .clickable(enabled = !used, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            letter.uppercase(), fontFamily = Festa.mono, fontWeight = FontWeight.Bold, fontSize = 14.sp,
            color = when { right -> Festa.onHot; wrong -> Festa.danger; else -> Festa.textLight },
        )
    }
}

@Composable
private fun Scoreboard(vm: PartyViewModel, g: HangmanGame) {
    if (g.scores.isEmpty()) return
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Festa.panel2).padding(11.dp)) {
        Text("PLACAR DA PARTIDA", style = Festa.label.copy(fontSize = 9.sp), modifier = Modifier.padding(bottom = 6.dp))
        g.scores.entries.sortedByDescending { it.value }.forEachIndexed { i, (id, pts) ->
            val name = gameName(vm, g.names, id)
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}º", fontFamily = Festa.mono, fontSize = 11.sp, color = if (i == 0) Festa.amber else Festa.textFaint, modifier = Modifier.width(26.dp))
                Text(avatarFor(name), fontSize = 15.sp)
                Spacer(Modifier.width(8.dp))
                Text(if (id == vm.myId) "você" else name, color = Festa.textLight, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$pts", fontFamily = Festa.mono, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (i == 0) Festa.hot else Festa.textDim)
            }
        }
    }
}

// ---------------- fim da rodada ----------------

@Composable
private fun HangmanRoundEnd(g: HangmanGame) {
    val r = g.lastRoundResult ?: run { GameHint("Preparando a próxima rodada...", center = true); return }
    val tone = if (r.won) Festa.hot else Festa.danger
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Festa.panel)
            .border(1.dp, tone.copy(alpha = 0.4f), RoundedCornerShape(18.dp)).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (r.won) "🎉 ACERTARAM!" else "💀 NÃO ROLOU DESSA VEZ", style = Festa.label.copy(color = tone))
        if (!r.word.isNullOrEmpty()) Text(r.word.uppercase(), fontFamily = Festa.display, fontSize = 44.sp, color = tone)
        if (r.won) Text("${r.setterName} ganhou ${r.setterPoints} pontos pela palavra", color = Festa.textDim, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
    Spacer(Modifier.height(14.dp))
    // o servidor já avançou a vez/rodada ao fechar essa — passou da 3ª, é o fim
    GameHint(if (g.round > HANGMAN_ROUNDS) "O resultado final vem já já..." else "Próxima rodada já já...", center = true)
}
