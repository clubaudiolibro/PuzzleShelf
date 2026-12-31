package it.clubaudiolibro.puzzleshelf.core

/** I sei giochi. [key] dà il nome al file dei puzzle e ai dati salvati: non va mai cambiato. */
enum class Game(val key: String, val title: String, val rule: String) {
    REGINE("regine", "Regine", "Una regina in ogni riga, colonna e zona. Due regine non si toccano mai, neanche in diagonale."),
    SOLE_LUNA("soleluna", "Sole e Luna", "Tanti pieni quanti vuoti in ogni riga e colonna, mai tre uguali di fila. Il segno = unisce due uguali, × due diversi."),
    PERCORSO("percorso", "Percorso", "Una sola linea che passa dai numeri in ordine e copre tutte le caselle. I tratti spessi sono muri."),
    SUDOKU("sudoku", "Mini Sudoku", "I numeri da 1 a 6, senza ripeterli in nessuna riga, colonna o riquadro."),
    RETTANGOLI("rettangoli", "Rettangoli", "Dividi la griglia in rettangoli. Ognuno contiene un solo numero, che dice di quante caselle è fatto."),
    PONTI("ponti", "Ponti", "Collega tutte le isole. Il numero dice quanti ponti arrivano, al massimo due per lato e mai incrociati.");

    companion object {
        fun of(key: String): Game? = entries.firstOrNull { it.key == key }
    }
}

/** I puzzle di ogni gioco vanno dal numero 1 al numero 1000, dal più facile al più difficile. */
enum class Tier(val title: String, val numbers: IntRange) {
    FACILE("Facile", 1..300),
    MEDIO("Medio", 301..700),
    DIFFICILE("Difficile", 701..1000);

    companion object {
        const val COUNT = 1000
        fun of(number: Int): Tier = entries.first { number in it.numbers }
    }
}
