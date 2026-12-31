package it.clubaudiolibro.puzzleshelf.core

/**
 * I sei giochi. [key] dà il nome al file dei puzzle e ai dati salvati: non va mai cambiato.
 * [rule] sta sotto la tavola; [rules] e [moves] nella pagina "Come si gioca".
 */
enum class Game(val key: String, val title: String, val rule: String, val rules: List<String>, val moves: List<String>) {
    REGINE(
        "regine", "Regine", "Una regina in ogni riga, colonna e settore colorato. Due regine non si toccano mai, neanche in diagonale.",
        listOf(
            "Metti una sola regina, segnata con una corona, in ogni riga, in ogni colonna e in ogni settore colorato.",
            "Due regine non possono toccarsi, neanche in diagonale.",
        ),
        listOf(
            "Un tocco esclude la casella, il secondo mette la regina, il terzo la libera.",
            "Trascina il dito per escludere tante caselle insieme.",
            "Con «Escludi in automatico» ogni regina esclude da sola la sua riga, la sua colonna e le caselle attorno.",
        ),
    ),
    SOLE_LUNA(
        "soleluna", "Sole e Luna", "Tanti soli quante lune in ogni riga e colonna, mai tre uguali di fila. Il segno = unisce due uguali, × due diversi.",
        listOf(
            "Riempi ogni casella con un sole o una luna.",
            "In ogni riga e in ogni colonna ci sono tanti soli quante lune.",
            "Mai tre simboli uguali di fila, in orizzontale o in verticale.",
            "Tra due caselle, il segno = vuol dire che sono uguali, il segno × che sono diverse.",
        ),
        listOf("Un tocco mette il sole, il secondo la luna, il terzo libera la casella.", "Le caselle con il fondo grigio sono già date e non si cambiano."),
    ),
    PERCORSO(
        "percorso", "Percorso", "Una sola linea che passa dai numeri in ordine e copre tutte le caselle. Tocca la linea per cancellarla fino a lì.",
        listOf(
            "Traccia una sola linea che parte dall'1 e tocca i numeri in ordine, fino all'ultimo.",
            "La linea deve passare una volta in tutte le caselle.",
            "I tratti neri spessi sono muri: non si attraversano.",
        ),
        listOf(
            "Trascina il dito per allungare la linea. Se trascinando ci ripassi sopra non si cancella niente.",
            "Per tornare indietro tocca un punto della linea: si cancella fino a lì e puoi ripartire.",
            "Il prossimo numero da raggiungere è quello colorato.",
        ),
    ),
    SUDOKU(
        "sudoku", "Mini Sudoku", "I numeri da 1 a 6, senza ripeterli in nessuna riga, colonna o riquadro.",
        listOf("Riempi la griglia con i numeri da 1 a 6.", "Nessun numero si ripete nella stessa riga, nella stessa colonna o nello stesso riquadro da 6 caselle."),
        listOf("Tocca una casella, poi il numero.", "Con «Note» segni in piccolo i numeri possibili."),
    ),
    RETTANGOLI(
        "rettangoli", "Rettangoli", "Dividi la griglia in rettangoli. Ognuno contiene un solo numero, che dice di quante caselle è fatto.",
        listOf(
            "Dividi tutta la griglia in rettangoli o quadrati, senza lasciare caselle vuote.",
            "Ogni rettangolo contiene un solo numero, che dice di quante caselle è fatto.",
        ),
        listOf(
            "Trascina il dito da un angolo all'altro del rettangolo.",
            "Quando il numero di caselle è giusto il rettangolo si riempie del suo colore.",
            "Un rettangolo nuovo non può coprire quelli già fatti: per cambiarne uno, toccalo e si cancella.",
        ),
    ),
    PONTI(
        "ponti", "Ponti", "Collega le isole con i ponti. Da ogni isola devono partire tanti ponti quanti ne dice il suo numero.",
        listOf(
            "I cerchi sono isole. Il numero dice quanti ponti devono partire in tutto da quell'isola.",
            "Un ponte va dritto, in orizzontale o in verticale, fino alla prima isola che incontra.",
            "Tra due isole ci possono essere uno o due ponti, non di più.",
            "I ponti non si incrociano mai.",
            "Alla fine da ogni isola si deve poter raggiungere qualsiasi altra.",
        ),
        listOf(
            "Trascina il dito da un'isola verso un'altra per mettere un ponte.",
            "Ripeti per farne due, e ancora per toglierli. Puoi anche toccare lo spazio tra le due isole.",
            "Un'isola piena di colore ha tutti i suoi ponti; se diventa nera ne ha troppi.",
        ),
    );

    /** Un puzzle minuscolo, mostrato già risolto nella pagina "Come si gioca". */
    val example: Puzzle by lazy {
        when (this) {
            REGINE -> Regine(4, "AABBAABBCCDDCCDD", "1302")
            SOLE_LUNA -> SoleLuna(4, "1......1.....1..", "=.......x.......", "......=.........", "1100001110100101")
            PERCORSO -> Percorso(3, listOf(1, 0, 2, 0, 0, 0, 3, 0, 0), "000200000", listOf(0, 3, 4, 1, 2, 5, 8, 7, 6))
            SUDOKU -> Sudoku("1..4....6.2..3...45...3..1.6....5..2", "123456456123231564564231312645645312")
            RETTANGOLI -> Rettangoli(4, listOf(0, 4, 0, 2, 0, 0, 0, 0, 0, 0, 6, 0, 4, 0, 0, 0), listOf(Rect(0, 0, 2, 2), Rect(0, 2, 1, 2), Rect(1, 2, 3, 2), Rect(2, 0, 2, 2)))
            PONTI -> Ponti(4, listOf(Island(0, 0, 3), Island(0, 3, 2), Island(3, 0, 3), Island(3, 3, 2)), listOf(listOf(0, 1, 1), listOf(0, 2, 2), listOf(1, 3, 1), listOf(2, 3, 1)))
        }
    }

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
