package it.clubaudiolibro.puzzleshelf.core

import java.time.LocalDate
import java.util.Locale
import kotlinx.serialization.Serializable

enum class Status { DA_FARE, IN_CORSO, COMPLETATO }

/** Quello che si ricorda di un puzzle. [state] è vuoto se non c'è una partita aperta. */
@Serializable
data class Record(
    val state: List<Int> = emptyList(),
    /** Tempo della partita aperta, in millisecondi. */
    val ms: Long = 0,
    /** Aiuti chiesti nella partita aperta. */
    val hints: Int = 0,
    /** Tutto il tempo passato su questo puzzle, anche rigiocandolo. */
    val totalMs: Long = 0,
    val done: Boolean = false,
    /** Tempo della prima volta che è stato completato. */
    val firstMs: Long = 0,
    /** Miglior tempo senza aiuti, 0 se non c'è. */
    val bestMs: Long = 0,
) {
    /** Completato almeno una volta senza aiuti. */
    val withoutHints: Boolean get() = done && bestMs > 0

    val status: Status get() = when {
        done -> Status.COMPLETATO
        state.isNotEmpty() -> Status.IN_CORSO
        else -> Status.DA_FARE
    }
}

@Serializable data class Position(val game: String, val number: Int)

/** Tutti i dati dell'app: è anche quello che finisce nel backup. */
@Serializable
data class Progress(
    val records: Map<String, Map<Int, Record>> = emptyMap(),
    /** I giorni (come numero progressivo) in cui è stato completato almeno un puzzle. */
    val days: Set<Long> = emptySet(),
    val last: Position? = null,
    /** In Regine: ogni regina esclude da sola riga, colonna e caselle attorno. */
    val autoExclude: Boolean = false,
    /** L'ultimo giorno in cui è stato completato un puzzle, e in quali giochi. */
    val gamesDay: Long = 0,
    val gamesOfDay: Set<String> = emptySet(),
    /** Almeno una volta sono stati completati puzzle di tutti i giochi nello stesso giorno. */
    val allGamesInADay: Boolean = false,
    /** Gli achievement il cui pezzo è già stato messo nella galleria. */
    val placed: Set<String> = emptySet(),
) {
    fun of(game: Game): Map<Int, Record> = records[game.key].orEmpty()
    fun record(game: Game, number: Int): Record = of(game)[number] ?: Record()

    private fun with(game: Game, number: Int, record: Record) =
        copy(records = records + (game.key to (of(game) + (number to record))), last = Position(game.key, number))

    fun opened(game: Game, number: Int) = copy(last = Position(game.key, number))

    /** Dopo una mossa. Con [state] vuoto il puzzle torna senza partita aperta. */
    fun played(game: Game, number: Int, state: List<Int>, hint: Boolean = false): Progress {
        val r = record(game, number)
        return with(game, number, r.copy(state = state, hints = r.hints + if (hint) 1 else 0))
    }

    fun timed(game: Game, number: Int, elapsed: Long): Progress {
        val r = record(game, number)
        return with(game, number, r.copy(ms = r.ms + elapsed, totalMs = r.totalMs + elapsed))
    }

    fun completed(game: Game, number: Int, today: LocalDate): Progress {
        val r = record(game, number)
        val best = when {
            r.hints > 0 -> r.bestMs
            r.bestMs == 0L -> r.ms.coerceAtLeast(1)
            else -> minOf(r.bestMs, r.ms.coerceAtLeast(1))
        }
        val saved = r.copy(state = emptyList(), done = true, firstMs = if (r.done) r.firstMs else r.ms, bestMs = best)
        val day = today.toEpochDay()
        val games = (if (gamesDay == day) gamesOfDay else emptySet()) + game.key
        return with(game, number, saved).copy(
            days = days + day, gamesDay = day, gamesOfDay = games, allGamesInADay = allGamesInADay || games.size == Game.entries.size,
        )
    }

    /** Rigioca da zero un puzzle già completato: resta completato, riparte il tempo. */
    fun replayed(game: Game, number: Int, state: List<Int>): Progress =
        with(game, number, record(game, number).copy(state = state, ms = 0, hints = 0))

    /** Il puzzle da proporre: l'ultimo aperto se è in corso, poi un altro in corso, poi il primo da fare. */
    fun next(game: Game, after: Int = 0): Int {
        val all = of(game)
        fun todo(n: Int) = all[n]?.done != true
        if (after > 0) return (after + 1..Tier.COUNT).firstOrNull(::todo) ?: (1..Tier.COUNT).firstOrNull(::todo) ?: after
        last?.takeIf { it.game == game.key && all[it.number]?.status == Status.IN_CORSO }?.let { return it.number }
        return all.filterValues { it.status == Status.IN_CORSO }.keys.minOrNull() ?: (1..Tier.COUNT).firstOrNull(::todo) ?: 1
    }
}

data class GameStats(val game: Game, val done: Int, val inProgress: Int, val totalMs: Long, val averageMs: Long, val bestMs: Long) {
    val todo get() = Tier.COUNT - done - inProgress
}

object Stats {
    /** I puzzle completati in tutti i giochi. */
    fun done(progress: Progress): Int = Game.entries.sumOf { g -> progress.of(g).values.count { it.done } }

    fun of(progress: Progress, game: Game): GameStats {
        val all = progress.of(game).values
        val done = all.filter { it.done }
        return GameStats(
            game = game,
            done = done.size,
            inProgress = all.count { it.status == Status.IN_CORSO },
            totalMs = all.sumOf { it.totalMs },
            averageMs = if (done.isEmpty()) 0 else done.sumOf { it.firstMs } / done.size,
            bestMs = done.map { it.bestMs }.filter { it > 0 }.minOrNull() ?: 0,
        )
    }

    /** Giorni di fila fino a oggi; se oggi non si è ancora giocato vale la serie fino a ieri. */
    fun streak(days: Set<Long>, today: LocalDate): Int {
        var day = today.toEpochDay()
        if (day !in days) day--
        var count = 0
        while (day in days) { count++; day-- }
        return count
    }

    fun longestStreak(days: Set<Long>): Int =
        days.filter { it - 1 !in days }.maxOfOrNull { start -> generateSequence(start) { it + 1 }.takeWhile { it in days }.count() } ?: 0
}

object Format {
    /** 2:14, oppure 1:02:14. */
    fun clock(ms: Long): String {
        val s = ms / 1000
        val tail = "%02d".format(s % 60)
        return if (s < 3600) "${s / 60}:$tail" else "${s / 3600}:${"%02d".format(s / 60 % 60)}:$tail"
    }

    /** 16h 44m, oppure 44m. */
    fun duration(ms: Long): String {
        val m = ms / 60000
        return if (m < 60) "${m}m" else "${m / 60}h ${"%02d".format(m % 60)}m"
    }

    /** 12,34% */
    fun percent(part: Int, total: Int): String = "%.2f%%".format(Locale.ITALY, part * 100.0 / total)

    fun count(n: Int): String = if (n < 1000) "$n" else "${n / 1000}.${"%03d".format(n % 1000)}"
    fun date(d: LocalDate): String = "%02d•%02d•%d".format(d.dayOfMonth, d.monthValue, d.year)
}
