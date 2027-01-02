package it.clubaudiolibro.puzzleshelf.core

import java.time.LocalDate

/** I conti che servono agli achievement, fatti una volta sola per tutti. */
class Tally(progress: Progress, today: LocalDate) {
    private val records = Game.entries.associateWith { g -> progress.of(g).filterValues { it.done } }
    private val longest = Stats.longestStreak(progress.days)
    private val streak = Stats.streak(progress.days, today)
    val days = progress.days.size
    val total = records.values.sumOf { it.size }
    val noHints = records.values.sumOf { all -> all.values.count { it.withoutHints } }
    val gamesWithHard = records.values.count { all -> all.keys.any { it in Tier.DIFFICILE.numbers } }
    val gamesInADay = if (progress.allGamesInADay) Game.entries.size else if (progress.gamesDay == today.toEpochDay()) progress.gamesOfDay.size else 0

    fun done(game: Game) = records.getValue(game).size
    fun noHints(game: Game, tier: Tier) = records.getValue(game).count { (n, r) -> n in tier.numbers && r.withoutHints }

    /** La serie in corso; una volta raggiunto [goal] resta raggiunto anche se la serie si interrompe. */
    fun streak(goal: Int) = if (longest >= goal) goal else streak
}

/** Un traguardo, sempre visibile con la sua condizione. [key] finisce nei dati salvati: non va mai cambiato. */
class Achievement(val key: String, val text: String, val goal: Int, val game: Game? = null, private val count: Tally.() -> Int) {
    fun value(tally: Tally): Int = tally.count().coerceAtMost(goal)
    fun reached(tally: Tally): Boolean = value(tally) >= goal
}

/** Le immagini della galleria: [side] × [side] pezzi, uno per achievement. */
enum class Picture(val key: String, val title: String, val side: Int, val achievements: List<Achievement>) {
    ARCIPELAGO(
        "arcipelago", "Arcipelago", 3,
        perGame("primo", 1, { "Completa il tuo primo puzzle di ${it.title}" }) { done(it) } + listOf(
            Achievement("tutti-in-un-giorno", "Completa un puzzle in tutti e sei i giochi nello stesso giorno", 6) { gamesInADay },
            Achievement("senza-aiuto-10", "Completa 10 puzzle senza usare «Aiuto»", 10) { noHints },
            Achievement("fila-3", "Completa almeno un puzzle al giorno per 3 giorni di fila", 3) { streak(3) },
        ),
    ),
    CASTELLO(
        "castello", "Castello", 4,
        perGame("50", 50, { "Completa 50 puzzle di ${it.title}" }) { done(it) } +
            perGame("medi-10", 10, { "Completa 10 puzzle medi di ${it.title} senza usare «Aiuto»" }) { noHints(it, Tier.MEDIO) } + listOf(
                Achievement("difficile-ovunque", "Completa un puzzle difficile in ognuno dei sei giochi", 6) { gamesWithHard },
                Achievement("totale-500", "Completa 500 puzzle in tutto", 500) { total },
                Achievement("fila-7", "Completa almeno un puzzle al giorno per 7 giorni di fila", 7) { streak(7) },
                Achievement("giorni-30", "Completa almeno un puzzle in 30 giorni diversi", 30) { days },
            ),
    ),
    CITTA(
        "citta", "Città", 5,
        perGame("250", 250, { "Completa 250 puzzle di ${it.title}" }) { done(it) } +
            perGame("500", 500, { "Completa 500 puzzle di ${it.title}" }) { done(it) } +
            perGame("difficili-25", 25, { "Completa 25 puzzle difficili di ${it.title} senza usare «Aiuto»" }) { noHints(it, Tier.DIFFICILE) } + listOf(
                Achievement("senza-aiuto-1000", "Completa 1.000 puzzle senza usare «Aiuto»", 1000) { noHints },
                Achievement("fila-14", "Completa almeno un puzzle al giorno per 14 giorni di fila", 14) { streak(14) },
                Achievement("fila-30", "Completa almeno un puzzle al giorno per 30 giorni di fila", 30) { streak(30) },
                Achievement("giorni-100", "Completa almeno un puzzle in 100 giorni diversi", 100) { days },
                Achievement("totale-25", "Completa il 25% di tutti i puzzle", 1500) { total },
                Achievement("totale-50", "Completa il 50% di tutti i puzzle", 3000) { total },
                Achievement("totale-100", "Completa tutti i puzzle", 6000) { total },
            ),
    );

    /** Il pezzo di ogni achievement: sparsi, così l'immagine non si riempie riga per riga. 7 non ha divisori in comune con 9, 16 e 25. */
    fun cell(index: Int): Int = (index * 7 + 3) % (side * side)
    fun at(cell: Int): Achievement = achievements.first { cell(achievements.indexOf(it)) == cell }

    companion object {
        val all: List<Achievement> = entries.flatMap { it.achievements }
        fun of(key: String): Picture? = entries.firstOrNull { it.key == key }
        fun of(achievement: Achievement): Picture = entries.first { achievement in it.achievements }
    }
}

private fun perGame(key: String, goal: Int, text: (Game) -> String, count: Tally.(Game) -> Int): List<Achievement> =
    Game.entries.map { g -> Achievement("$key-${g.key}", text(g), goal, g) { count(g) } }

enum class Piece { MANCANTE, DA_METTERE, AL_SUO_POSTO }

/** La galleria com'è adesso. */
class Gallery(private val progress: Progress, today: LocalDate) {
    private val tally = Tally(progress, today)

    fun value(a: Achievement): Int = a.value(tally)
    fun piece(a: Achievement): Piece = when {
        !a.reached(tally) -> Piece.MANCANTE
        a.key in progress.placed -> Piece.AL_SUO_POSTO
        else -> Piece.DA_METTERE
    }
    fun placed(picture: Picture): Int = picture.achievements.count { piece(it) == Piece.AL_SUO_POSTO }
    fun isComplete(picture: Picture): Boolean = placed(picture) == picture.achievements.size

    /** I pezzi vinti che aspettano di essere messi. */
    val waiting: List<Achievement> = Picture.all.filter { piece(it) == Piece.DA_METTERE }

    /** L'immagine da aprire: quella con un pezzo da mettere, altrimenti la prima da finire. */
    val current: Picture get() = waiting.firstOrNull()?.let { Picture.of(it) } ?: Picture.entries.firstOrNull { !isComplete(it) } ?: Picture.entries.last()
}
