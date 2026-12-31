package it.clubaudiolibro.puzzleshelf.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PuzzleTest {
    private fun all(game: Game) = File("../app/src/main/assets/puzzle/${game.key}.jsonl").readLines().filter { it.isNotBlank() }.map { Puzzle.parse(game, it) }

    @Test
    fun `ogni gioco ha mille puzzle diversi, risolvibili e senza errori nella soluzione`() {
        for (game in Game.entries) {
            val puzzles = all(game)
            assertEquals(Tier.COUNT, puzzles.size, game.title)
            puzzles.forEachIndexed { i, p ->
                val name = "${game.title} ${i + 1}"
                assertTrue(p.isValid(p.initial), name)
                assertFalse(p.isSolved(p.initial), name)
                assertTrue(p.isValid(p.solved), name)
                assertTrue(p.isSolved(p.solved), name)
                assertTrue(p.errors(p.solved).isEmpty(), name)
                assertTrue(p.errors(p.initial).isEmpty(), name)
                assertEquals(p.progress(p.solved).second, p.progress(p.solved).first, name)
            }
        }
    }

    @Test
    fun `gli aiuti da soli portano alla soluzione`() {
        for (game in Game.entries) for (p in all(game).filterIndexed { i, _ -> i % 25 == 0 }) {
            var state = p.initial
            var steps = 0
            while (!p.isSolved(state)) {
                state = p.hint(state)!!.state
                assertTrue(p.isValid(state))
                assertTrue(++steps < 200)
            }
            assertNull(p.hint(state))
        }
    }

    @Test
    fun `regine, due che si toccano sono un errore e l'aiuto toglie quella sbagliata`() {
        val p = all(Game.REGINE).first() as Regine
        val right = p.solved.indexOf(Regine.QUEEN)
        val wrong = p.solved.indices.first { p.solved[it] != Regine.QUEEN && p.attacks(it, right) }
        val state = p.initial.with(right, Regine.QUEEN).with(wrong, Regine.QUEEN)
        assertEquals(setOf(right, wrong), p.errors(state))
        assertEquals(Regine.EXCLUDED, p.hint(state)!!.state[wrong])
    }

    @Test
    fun `sole e luna, le caselle date non si toccano e tre di fila sono un errore`() {
        val p = all(Game.SOLE_LUNA).first() as SoleLuna
        val given = p.initial.indices.first { p.isGiven(it) }
        assertEquals(p.initial, p.next(p.initial, given))
        assertTrue(p.errors(List(p.n * p.n) { SoleLuna.SUN }).containsAll(listOf(0, 1, 2)))
    }

    @Test
    fun `percorso, la linea torna indietro e non passa dai muri`() {
        val p = all(Game.PERCORSO).first() as Percorso
        val path = p.solved.subList(0, 6)
        assertEquals(path.subList(0, 3), p.go(path, path[2]))
        for (puzzle in all(Game.PERCORSO).take(200).map { it as Percorso }) for (c in 0 until puzzle.n * puzzle.n) {
            if (puzzle.wallRight(c)) assertFalse(puzzle.open(c, c + 1))
            if (puzzle.wallBelow(c)) assertFalse(puzzle.open(c + puzzle.n, c))
        }
        // rifatta casella per casella, la soluzione si può disegnare davvero
        assertEquals(p.solved, p.solved.fold(p.initial) { now, c -> if (c == now.last()) now else p.go(now, c) })
    }

    @Test
    fun `sudoku, note e numeri`() {
        val p = all(Game.SUDOKU).first() as Sudoku
        val cell = p.initial.indices.first { it < Sudoku.CELLS && !p.isGiven(it) }
        val noted = p.note(p.note(p.initial, cell, 2), cell, 5)
        assertEquals((1 shl 2) or (1 shl 5), noted[Sudoku.CELLS + cell])
        val put = p.put(noted, cell, p.solved[cell])
        assertEquals(p.solved[cell], put[cell])
        assertEquals(0, put[Sudoku.CELLS + cell])
        assertEquals(0, p.put(put, cell, p.solved[cell])[cell])
        val given = p.initial.indices.first { p.isGiven(it) }
        assertEquals(p.initial, p.put(p.initial, given, 1))
    }

    @Test
    fun `rettangoli, quello nuovo sostituisce quelli che copre`() {
        val p = all(Game.RETTANGOLI).first() as Rettangoli
        val whole = p.add(p.solved, Rect(0, 0, p.n, p.n))
        assertEquals(listOf(Rect(0, 0, p.n, p.n)), p.rects(whole))
        assertFalse(p.fits(Rect(0, 0, p.n, p.n)))
        assertTrue(p.removeAt(whole, 3).isEmpty())
    }

    @Test
    fun `ponti, uno due nessuno e mai incrociati`() {
        for (p in all(Game.PONTI).map { it as Ponti }) for (a in p.links.indices) for (b in p.links.indices) {
            if (!p.crosses(p.links[a], p.links[b])) continue
            val state = p.next(p.initial, a)
            assertEquals(state, p.next(state, b))
            assertFalse(p.isValid(state.with(b, 1)))
        }
        val p = all(Game.PONTI).first() as Ponti
        assertEquals(p.initial, p.next(p.next(p.next(p.initial, 0), 0), 0))
        assertNotEquals(p.initial, p.next(p.initial, 0))
    }
}
