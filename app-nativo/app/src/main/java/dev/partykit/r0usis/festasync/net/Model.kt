package dev.partykit.r0usis.festasync.net

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// Espelho do `playback` que o servidor manda na mensagem {type:'state'} (ver
// defaultPlaybackState() em party/server.js). Só os campos que o app usa até agora — o resto
// (jogos, compartilhar tela...) é ignorado na leitura (ignoreUnknownKeys) e entra aqui
// conforme cada parte for sendo feita.

// a hospedagem do PartyKit fechou em 23/10/2026: o servidor agora roda na Cloudflare (PartyServer)
const val SERVER_HOST = "festa-sync.festa-sync-server.workers.dev"

val ProtocolJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    encodeDefaults = true
}

@Serializable
data class QueueItem(
    val qid: String = "",
    val videoId: String = "",
    val title: String = "",
    val thumb: String = "",
    val artist: String = "",
    val addedBy: String = "",
    val isLive: Boolean = false,
)

@Serializable
data class ChatMessage(
    val id: String = "",
    val clientId: String? = null,
    val name: String = "",
    val text: String = "",
    val image: String? = null, // data URL (jpeg em base64) — igual o site manda
    val ts: Long = 0,
)

@Serializable
data class PlaybackState(
    val queue: List<QueueItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val position: Double = 0.0,
    val updatedAt: Long = 0,
    val hostName: String? = null,
    val screenSharerId: String? = null,
    val chatLog: List<ChatMessage> = emptyList(),
    val drawGame: DrawGame = DrawGame(),
    val mimicGame: MimicGame = MimicGame(),
    val contextoGame: ContextoGame = ContextoGame(),
    val hangmanGame: HangmanGame = HangmanGame(),
    val stopGame: StopGame = StopGame(),
) {
    val current: QueueItem? get() = queue.getOrNull(currentIndex)

    // mesma conta do computeEstimatedPosition() do site e do servidor
    fun estimatedPosition(now: Long = System.currentTimeMillis()): Double {
        if (currentIndex < 0) return 0.0
        if (!isPlaying) return position
        return position + (now - updatedAt) / 1000.0
    }
}

// Jogo de desenho — espelho de defaultDrawGameState() em party/server.js. Quem manda é o
// servidor (convite, ordem, cronômetro de 60s, pontos); quem adivinha fala em voz alta e quem
// desenha marca quem acertou.
@Serializable
data class DrawGame(
    val phase: String = "idle", // idle | inviting | choosing | drawing | finished
    val hostId: String? = null,
    val invitedIds: List<String> = emptyList(),
    val acceptedIds: List<String> = emptyList(),
    val order: List<String> = emptyList(),
    val round: Int = 0,
    val turnIndex: Int = 0,
    val currentDrawerId: String? = null,
    val currentDrawerName: String? = null,
    val wordLength: Int = 0,
    val turnStartedAt: Long? = null,
    val scores: Map<String, Int> = emptyMap(),
    val names: Map<String, String> = emptyMap(),
    val lastGuess: LastGuess? = null,
)

@Serializable
data class LastGuess(val guesserId: String = "", val guesserName: String = "", val points: Int = 0, val drawerPoints: Int = 0)

// Mimic Party — espelho de defaultMimicGameState() em party/server.js
@Serializable
data class MimicGame(
    val phase: String = "idle", // idle | inviting | playing | turnResult | finished
    val hostId: String? = null,
    val invitedIds: List<String> = emptyList(),
    val acceptedIds: List<String> = emptyList(),
    val names: Map<String, String> = emptyMap(),
    val order: List<String> = emptyList(),
    val totalRounds: Int = 3,
    val round: Int = 0,
    val turnIndex: Int = 0,
    val currentSound: MimicSound? = null,
    val currentPerformerId: String? = null,
    val currentPerformerName: String? = null,
    val turnStartedAt: Long = 0,
    val scores: Map<String, Int> = emptyMap(),
    val roundScores: Map<String, Int> = emptyMap(),
    val lastPerformance: MimicPerformance? = null,
)

/** src é relativo ao servidor: /mimic/sons/... (pasta do projeto) ou /parties/main/mimic-library?clip=... */
@Serializable
data class MimicSound(val id: String = "", val nome: String = "", val src: String = "")

@Serializable
data class MimicPerformance(val clientId: String = "", val name: String = "", val score: Int = 0)

// Jogo do Contexto — espelho de defaultContextoGameState() em party/server.js. A palavra
// secreta só o servidor sabe; cada palpite volta com a posição (rank 0 = a palavra, 1 = a mais
// parecida...; null = palavra que o servidor não conhece).
@Serializable
data class ContextoGame(
    val phase: String = "idle", // idle | inviting | playing | roundEnd | finished
    val hostId: String? = null,
    val invitedIds: List<String> = emptyList(),
    val acceptedIds: List<String> = emptyList(),
    val order: List<String> = emptyList(),
    val round: Int = 0,
    val names: Map<String, String> = emptyMap(),
    val scores: Map<String, Int> = emptyMap(),
    val guesses: List<ContextoGuess> = emptyList(), // já vem da mais perto pra mais longe
    val lastRoundResult: ContextoResult? = null,
)

@Serializable
data class ContextoGuess(val word: String = "", val norm: String = "", val rank: Int? = null, val byId: String = "", val byName: String = "", val ts: Long = 0)

@Serializable
data class ContextoResult(val word: String = "", val winnerId: String = "", val winnerName: String = "", val points: Int = 0, val guessCount: Int = 0)

// Forca — espelho de defaultHangmanState() em party/server.js. A palavra secreta só o servidor
// sabe; aqui chega só o tamanho e as letras já reveladas (null = ainda escondida).
@Serializable
data class HangmanGame(
    val phase: String = "idle", // idle | inviting | setting | playing | roundEnd | finished
    val hostId: String? = null,
    val invitedIds: List<String> = emptyList(),
    val acceptedIds: List<String> = emptyList(),
    val order: List<String> = emptyList(),
    val round: Int = 0,
    val turnIndex: Int = 0,
    val currentSetterId: String? = null,
    val currentSetterName: String? = null,
    val wordLength: Int = 0,
    val guessedLetters: List<String> = emptyList(),
    val wrongLetters: List<String> = emptyList(),
    val revealedPattern: List<String?> = emptyList(),
    val turnStartedAt: Long? = null,
    val scores: Map<String, Int> = emptyMap(),
    val names: Map<String, String> = emptyMap(),
    val lastRoundResult: HangmanResult? = null,
    val wordTheme: String? = null, // rótulo do tema quando a palavra foi sorteada; null = digitada
)

@Serializable
data class HangmanResult(val won: Boolean = false, val word: String? = null, val setterId: String = "", val setterName: String = "", val setterPoints: Int = 0)

// Roleta de categorias (Stop) — espelho de defaultStopGameState() em party/server.js. Quem tem a
// vez sorteia a letra; o cronômetro de 30s é do servidor (passa a vez sozinho). A resposta é
// falada, ninguém digita.
@Serializable
data class StopGame(
    val phase: String = "idle", // idle | inviting | playing | finished
    val hostId: String? = null,
    val invitedIds: List<String> = emptyList(),
    val acceptedIds: List<String> = emptyList(),
    val order: List<String> = emptyList(),
    val turnIndex: Int = 0,
    val names: Map<String, String> = emptyMap(),
    val theme: String = "",
    val usedLetters: List<String> = emptyList(),
    val currentLetter: String? = null,
    val currentPickerId: String? = null,
    val currentPickerName: String? = null,
    val roundStartedAt: Long? = null,
)

/** as reações que dá pra mandar — a mesma lista do site e dos servidores */
val REACTIONS = listOf("😂", "❤️", "🔥", "👏", "🎉", "😮", "😢")

/** uma reação subindo pela tela (x de 0 a 1 = posição na largura; sway = quanto balança, em dp) */
data class FloatingReaction(val id: Long, val emoji: String, val name: String, val x: Float, val durationMs: Int, val sway: Float)

/** um ponto do desenho, nas coordenadas fixas do quadro (320 x 220) — igual o canvas do site */
@Serializable
data class DrawPoint(val x: Float = 0f, val y: Float = 0f)

@Serializable
data class Member(val clientId: String = "", val name: String = "Convidado")

// mesmos emojis e a mesma conta do avatarFor() do site — a mesma pessoa aparece com o
// mesmo avatar no app e no site
private val PARTY_AVATARS = listOf("🥳", "🎉", "🕺", "💃", "🎊", "🤩", "😜", "🍾")
fun avatarFor(name: String): String {
    var hash = 0L
    for (ch in name) hash = (hash * 31 + ch.code) and 0xFFFFFFFFL
    return PARTY_AVATARS[(hash % PARTY_AVATARS.size).toInt()]
}

// igual sanitizeCode() do site: só letras e números, maiúsculas, até 12
fun sanitizeRoomCode(raw: String): String =
    raw.trim().uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(12)

// igual parseVideoId() do site
fun parseVideoId(raw: String): String? {
    val input = raw.trim()
    // código de vídeo solto (11 caracteres) — mas só se parecer código mesmo (tem número,
    // - ou _, ou maiúscula no meio): uma palavra comum de 11 letras é busca por nome, não link
    if (Regex("^[\\w-]{11}$").matches(input) && (input.any { it.isDigit() || it == '-' || it == '_' } || input.drop(1).any { it.isUpperCase() })) return input
    val uri = try { android.net.Uri.parse(input) } catch (e: Exception) { return null }
    val host = uri.host ?: return null
    if (host.contains("youtu.be")) return uri.path?.trimStart('/')?.take(11)?.takeIf { it.length == 11 }
    uri.getQueryParameter("v")?.let { return it.take(11) }
    Regex("/(shorts|embed|live)/([\\w-]{11})").find(uri.path ?: "")?.let { return it.groupValues[2] }
    return null
}
