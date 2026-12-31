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
    fun `percorso, ripassare non cancella, un tocco riporta indietro, i muri fermano`() {
        val p = all(Game.PERCORSO).first() as Percorso
        val path = p.solved.subList(0, 6)
        for (c in path) assertEquals(path, p.go(path, c))
        val whole = p.solved.dropLast(1)
        whole.forEachIndexed { i, c -> assertEquals(whole.subList(0, i + 1), p.start(whole, c)) }
        assertEquals(p.solved.subList(0, 2), p.start(p.initial, p.solved[1]))
        assertEquals(1, p.nextNumber(p.initial))
        assertEquals(2, p.nextNumber(p.solved.subList(0, 2)))
        assertNull(p.nextNumber(p.solved))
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
    fun `rettangoli, quello nuovo non copre quelli già fatti`() {
        val p = all(Game.RETTANGOLI).first() as Rettangoli
        assertEquals(p.solved, p.add(p.solved, Rect(0, 0, p.n, p.n)))
        val one = p.add(p.initial, Rect(1, 2, 2, 2))
        assertEquals(one, p.add(one, Rect(2, 3, 2, 2)))
        assertEquals(Rect(0, 0, 1, 2), p.draw(p.initial, 1, 0))
        // trascinando contro un altro rettangolo ci si ferma prima; da dentro non si disegna
        assertEquals(Rect(1, 0, 2, 2), p.draw(one, p.n, 2 * p.n + 4))
        assertNull(p.draw(one, p.n + 2, 0))
        val whole = p.add(p.initial, Rect(0, 0, p.n, p.n))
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

    @Test
    fun `regine, le caselle escluse in automatico seguono le regine`() {
        val p = all(Game.REGINE).first() as Regine
        val n = p.n
        val cell = 2 * n + 2
        val state = p.initial.with(cell, Regine.QUEEN)
        val row = (0 until n).map { 2 * n + it }
        val column = (0 until n).map { it * n + 2 }
        val around = listOf(n + 1, n + 3, 3 * n + 1, 3 * n + 3)
        assertEquals((row + column + around).toSet() - cell, p.autoExcluded(state))
        assertTrue(p.autoExcluded(p.initial).isEmpty())
        // su una casella già esclusa il primo tocco mette la regina, altrove esclude
        assertEquals(Regine.QUEEN, p.next(state, 2 * n, auto = true)[2 * n])
        assertEquals(Regine.EXCLUDED, p.next(state, 2 * n)[2 * n])
        assertEquals(Regine.EXCLUDED, p.next(state, n * n - 1, auto = true)[n * n - 1])
        // con le altre regine al loro posto, quella che manca non viene mai esclusa
        for (q in all(Game.REGINE).map { it as Regine }) for (c in q.solved.indices) {
            if (q.solved[c] == Regine.QUEEN) assertFalse(c in q.autoExcluded(q.solved.with(c, Regine.EMPTY)))
        }
    }

    @Test
    fun `rettangoli, ognuno ha il suo colore`() {
        for (p in all(Game.RETTANGOLI).map { it as Rettangoli }) {
            val rects = p.rects(p.solved)
            val colors = rects.map { p.color(it)!! }
            assertEquals(minOf(rects.size, Rettangoli.COLORS), colors.toSet().size)
            for (a in rects.indices) for (b in 0 until a) if (rects[a].touches(rects[b])) assertNotEquals(colors[a], colors[b])
            assertNull(p.color(Rect(0, 0, p.n, p.n)))
        }
    }

    @Test
    fun `gli esempi delle istruzioni sono giusti`() {
        for (game in Game.entries) {
            val p = game.example
            assertTrue(p.isValid(p.initial) && p.isValid(p.solved) && p.isSolved(p.solved), game.title)
            assertTrue(p.errors(p.solved).isEmpty(), game.title)
            assertEquals(p.progress(p.solved).second, p.progress(p.solved).first, game.title)
        }
    }
}
