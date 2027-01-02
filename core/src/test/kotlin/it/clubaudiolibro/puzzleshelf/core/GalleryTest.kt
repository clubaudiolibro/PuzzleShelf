package it.clubaudiolibro.puzzleshelf.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GalleryTest {
    private val today = LocalDate.of(2027, 1, 2)
    private fun achievement(key: String) = Picture.all.first { it.key == key }
    private fun Progress.solve(game: Game, number: Int, day: LocalDate = today, hint: Boolean = false) =
        played(game, number, listOf(1), hint).timed(game, number, 1000).completed(game, number, day)
    private fun Progress.value(key: String, day: LocalDate = today) = Gallery(this, day).value(achievement(key))

    @Test
    fun `un pezzo per ogni achievement`() {
        for (p in Picture.entries) {
            assertEquals(p.side * p.side, p.achievements.size)
            assertEquals(p.achievements.indices.toSet(), p.achievements.indices.map(p::cell).toSet())
            for (i in p.achievements.indices) assertEquals(p.achievements[i], p.at(p.cell(i)))
        }
        assertEquals(50, Picture.all.map { it.key }.toSet().size)
        assertEquals(50, Picture.all.map { it.text }.toSet().size)
    }

    @Test
    fun `all'inizio mancano tutti, alla fine ci sono tutti`() {
        assertTrue(Picture.all.all { Gallery(Progress(), today).piece(it) == Piece.MANCANTE })
        val record = Record(done = true, firstMs = 1, bestMs = 1)
        val full = Progress(
            records = Game.entries.associate { g -> g.key to (1..Tier.COUNT).associateWith { record } },
            days = (0L until 100).map { today.toEpochDay() - it }.toSet(), allGamesInADay = true,
        )
        assertEquals(50, Gallery(full, today).waiting.size)
        val placed = Gallery(full.copy(placed = Picture.all.map { it.key }.toSet()), today)
        assertTrue(Picture.entries.all(placed::isComplete))
    }

    @Test
    fun `il pezzo vinto aspetta di essere messo`() {
        var p = Progress().solve(Game.REGINE, 1)
        assertEquals(listOf("primo-regine"), Gallery(p, today).waiting.map { it.key })
        p = p.copy(placed = p.placed + "primo-regine")
        assertEquals(Piece.AL_SUO_POSTO, Gallery(p, today).piece(achievement("primo-regine")))
        assertEquals(1, Gallery(p, today).placed(Picture.ARCIPELAGO))
        assertEquals(p, Backup.decode(Backup.encode(p, 1)))
    }

    @Test
    fun `con un aiuto non conta fra i puzzle senza aiuto, rigiocandolo sì`() {
        var p = Progress().solve(Game.PONTI, 400, hint = true).solve(Game.PONTI, 800)
        assertEquals(listOf(1, 0, 1), listOf("senza-aiuto-10", "medi-10-ponti", "difficili-25-ponti").map { p.value(it) })
        p = p.replayed(Game.PONTI, 400, listOf(0)).solve(Game.PONTI, 400)
        assertEquals(1, p.value("medi-10-ponti"))
        assertEquals(1, p.value("difficile-ovunque"))
    }

    @Test
    fun `sei giochi nello stesso giorno`() {
        val games = Game.entries
        var p = games.take(4).fold(Progress()) { q, g -> q.solve(g, 1) }
        assertEquals(4, p.value("tutti-in-un-giorno"))
        // il giorno dopo si ricomincia
        val tomorrow = today.plusDays(1)
        assertEquals(0, p.value("tutti-in-un-giorno", tomorrow))
        p = games.drop(4).fold(p) { q, g -> q.solve(g, 1, tomorrow) }
        assertFalse(p.allGamesInADay)
        p = games.fold(p) { q, g -> q.solve(g, 2, tomorrow) }
        // e una volta ottenuto resta
        assertEquals(6, p.value("tutti-in-un-giorno", today.plusDays(9)))
    }

    @Test
    fun `i giorni di fila restano vinti`() {
        val p = (0L..2).fold(Progress()) { q, d -> q.solve(Game.SUDOKU, 1, today.plusDays(d)) }
        assertEquals(3, p.value("fila-3", today.plusDays(50)))
        assertEquals(3, p.value("fila-7", today.plusDays(2)))
        assertEquals(0, p.value("fila-7", today.plusDays(50)))
    }
}
