package dev.partykit.r0usis.festasync

import kotlin.random.Random

// 2048 — jogo solo, igual o do site (t2048* em public/index.html): sem sala, sem servidor.
// O tabuleiro é uma lista de 16 casas (linha por linha); 0 = casa vazia.
object T2048 {
    const val SIZE = 4
    enum class Dir { Left, Right, Up, Down }

    data class MoveResult(val board: List<Int>, val gained: Int, val moved: Boolean)

    fun empty(): List<Int> = List(SIZE * SIZE) { 0 }

    /** põe um 2 (90%) ou um 4 numa casa vazia; devolve o tabuleiro novo e onde nasceu (-1 se não coube) */
    fun spawn(board: List<Int>, rnd: Random = Random.Default): Pair<List<Int>, Int> {
        val empties = board.indices.filter { board[it] == 0 }
        if (empties.isEmpty()) return board to -1
        val at = empties[rnd.nextInt(empties.size)]
        return board.toMutableList().also { it[at] = if (rnd.nextDouble() < 0.9) 2 else 4 } to at
    }

    /** empurra e junta UMA linha pra esquerda (cada peça junta no máximo uma vez por jogada) */
    fun slideLeft(row: List<Int>): Pair<List<Int>, Int> {
        val vals = row.filter { it != 0 }
        val out = ArrayList<Int>(SIZE)
        var gained = 0
        var i = 0
        while (i < vals.size) {
            if (i < vals.size - 1 && vals[i] == vals[i + 1]) {
                val v = vals[i] * 2
                out += v; gained += v; i += 2
            } else {
                out += vals[i]; i++
            }
        }
        while (out.size < SIZE) out += 0
        return out to gained
    }

    /** as casas de cada "linha" na direção do movimento, da que bate na parede pra trás */
    private fun lines(dir: Dir): List<List<Int>> = (0 until SIZE).map { k ->
        (0 until SIZE).map { j ->
            when (dir) {
                Dir.Left -> k * SIZE + j
                Dir.Right -> k * SIZE + (SIZE - 1 - j)
                Dir.Up -> j * SIZE + k
                Dir.Down -> (SIZE - 1 - j) * SIZE + k
            }
        }
    }

    fun move(board: List<Int>, dir: Dir): MoveResult {
        val out = board.toMutableList()
        var gained = 0
        for (idx in lines(dir)) {
            val (row, g) = slideLeft(idx.map { board[it] })
            gained += g
            idx.forEachIndexed { j, at -> out[at] = row[j] }
        }
        return MoveResult(out, gained, out != board)
    }

    fun hasMovesLeft(board: List<Int>): Boolean {
        for (r in 0 until SIZE) for (c in 0 until SIZE) {
            val v = board[r * SIZE + c]
            if (v == 0) return true
            if (c < SIZE - 1 && v == board[r * SIZE + c + 1]) return true
            if (r < SIZE - 1 && v == board[(r + 1) * SIZE + c]) return true
        }
        return false
    }
}
