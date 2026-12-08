package dev.partykit.r0usis.festasync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Regras do 2048 (as mesmas do site). Rodar: ./gradlew testDebugUnitTest
class T2048Test {
    @Test fun juntaCadaPecaUmaVezSo() {
        assertEquals(listOf(4, 4, 0, 0) to 8, T2048.slideLeft(listOf(2, 2, 2, 2)))
        assertEquals(listOf(4, 2, 0, 0) to 4, T2048.slideLeft(listOf(2, 2, 2, 0)))
        assertEquals(listOf(8, 4, 0, 0) to 8, T2048.slideLeft(listOf(4, 4, 0, 4)))
        assertEquals(listOf(2, 4, 2, 0) to 0, T2048.slideLeft(listOf(0, 2, 4, 2)))
    }

    @Test fun moveNasQuatroDirecoes() {
        val b = listOf(
            2, 0, 0, 2,
            0, 0, 0, 0,
            2, 0, 0, 0,
            0, 0, 0, 0,
        )
        assertEquals(listOf(4, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0), T2048.move(b, T2048.Dir.Left).board)
        assertEquals(listOf(0, 0, 0, 4, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0), T2048.move(b, T2048.Dir.Right).board)
        assertEquals(listOf(4, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0), T2048.move(b, T2048.Dir.Up).board)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 0, 0, 2), T2048.move(b, T2048.Dir.Down).board)
        assertEquals(4, T2048.move(b, T2048.Dir.Up).gained)
    }

    @Test fun naoMexeNaoConta() {
        val b = listOf(2, 4, 0, 0) + List(12) { 0 }
        assertFalse(T2048.move(b, T2048.Dir.Left).moved)
        assertTrue(T2048.move(b, T2048.Dir.Right).moved)
    }

    @Test fun fimDeJogo() {
        val travado = listOf(2, 4, 2, 4, 4, 2, 4, 2, 2, 4, 2, 4, 4, 2, 4, 2)
        assertFalse(T2048.hasMovesLeft(travado))
        assertTrue(T2048.hasMovesLeft(travado.toMutableList().also { it[1] = 2 }))
    }

    @Test fun nasceSoEmCasaVazia() {
        val cheio = List(16) { 2 }
        assertEquals(-1, T2048.spawn(cheio).second)
        val (b, at) = T2048.spawn(T2048.empty())
        assertTrue(b[at] == 2 || b[at] == 4)
        assertEquals(1, b.count { it != 0 })
    }
}
