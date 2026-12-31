package it.clubaudiolibro.puzzleshelf.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ProgressTest {
    private val today = LocalDate.of(2026, 12, 30)
    private val game = Game.REGINE

    @Test
    fun `da fare, in corso, completato`() {
        var p = Progress()
        assertEquals(Status.DA_FARE, p.record(game, 1).status)
        assertEquals(1, p.next(game))
        p = p.played(game, 4, listOf(1)).timed(game, 4, 60_000)
        assertEquals(Status.IN_CORSO, p.record(game, 4).status)
        assertEquals(4, p.next(game))
        p = p.completed(game, 4, today)
        assertEquals(Status.COMPLETATO, p.record(game, 4).status)
        assertEquals(1, p.next(game))
        assertEquals(5, p.next(game, after = 4))
        val s = Stats.of(p, game)
        assertEquals(listOf<Number>(1, 0, 999, 60_000L, 60_000L, 60_000L), listOf(s.done, s.inProgress, s.todo, s.totalMs, s.averageMs, s.bestMs))
    }

    @Test
    fun `rigiocare migliora il record ma non cambia la media né il numero di completati`() {
        var p = Progress().timed(game, 1, 90_000).completed(game, 1, today)
        p = p.replayed(game, 1, listOf(0)).timed(game, 1, 30_000).completed(game, 1, today)
        val s = Stats.of(p, game)
        assertEquals(1, s.done)
        assertEquals(90_000, s.averageMs)
        assertEquals(30_000, s.bestMs)
        assertEquals(120_000, s.totalMs)
        // con un aiuto il tempo non fa record
        p = p.replayed(game, 1, listOf(0)).timed(game, 1, 5_000).played(game, 1, listOf(1), hint = true).completed(game, 1, today)
        assertEquals(30_000, Stats.of(p, game).bestMs)
    }

    @Test
    fun `giorni di fila`() {
        val d = today.toEpochDay()
        assertEquals(0, Stats.streak(emptySet(), today))
        assertEquals(3, Stats.streak(setOf(d, d - 1, d - 2, d - 4), today))
        assertEquals(2, Stats.streak(setOf(d - 1, d - 2), today))
        assertEquals(0, Stats.streak(setOf(d - 2), today))
        assertEquals(4, Stats.longestStreak(setOf(d, d - 10, d - 11, d - 12, d - 13)))
        assertEquals(0, Stats.longestStreak(emptySet()))
    }

    @Test
    fun `tempi e numeri`() {
        assertEquals("2:14", Format.clock(134_000))
        assertEquals("1:02:05", Format.clock(3_725_000))
        assertEquals("44m", Format.duration(44 * 60_000L))
        assertEquals("16h 04m", Format.duration((16 * 60 + 4) * 60_000L))
        assertEquals("0,00%", Format.percent(0, 6000))
        assertEquals("20,47%", Format.percent(1228, 6000))
        assertEquals("99,98%", Format.percent(5999, 6000))
        assertEquals("100,00%", Format.percent(6000, 6000))
        assertEquals("1.028", Format.count(1028))
        assertEquals("30•12•2026", Format.date(today))
    }

    @Test
    fun `backup andata e ritorno senza perdite`() {
        val p = Progress(autoExclude = true).played(game, 7, listOf(0, 1, 2)).timed(Game.PONTI, 1000, 5).completed(Game.PONTI, 1000, today)
        assertEquals(p, Backup.decode(Backup.encode(p, 1)))
    }

    @Test
    fun `i dati delle versioni vecchie si leggono ancora`() {
        // fino alla 1.1.1 c'era anche "showErrors"
        val old = Backup.encode(Progress(autoExclude = true), 1).replace("\"autoExclude\"", "\"showErrors\":false,\"autoExclude\"")
        assertTrue("showErrors" in old)
        assertEquals(Progress(autoExclude = true), Backup.decode(old))
    }

    @Test
    fun `un file sbagliato viene rifiutato`() {
        val good = Backup.encode(Progress().played(game, 7, listOf(0)), 1)
        for (bad in listOf("", "ciao", good.replace("PuzzleShelf", "Altro"), good.replace("\"formatVersion\":1", "\"formatVersion\":9"), good.replace("\"7\"", "\"1001\""), good.replace("regine", "dama"))) {
            assertTrue(bad != good)
            assertFailsWith<BackupException> { Backup.decode(bad) }
        }
    }
}
