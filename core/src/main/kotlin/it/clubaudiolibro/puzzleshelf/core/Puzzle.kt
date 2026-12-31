package it.clubaudiolibro.puzzleshelf.core

import kotlin.math.abs
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Un aiuto: la partita dopo la mossa suggerita e cosa è cambiato. */
data class Hint(val state: List<Int>, val message: String)

/**
 * Un puzzle con la sua unica soluzione. La partita è una lista di interi, il cui significato
 * dipende dal gioco: così si salva e si copia allo stesso modo per tutti.
 */
sealed class Puzzle {
    abstract val n: Int
    abstract val initial: List<Int>
    abstract val solved: List<Int>
    abstract fun isSolved(state: List<Int>): Boolean

    /** Una partita salvata o ripristinata può essere usata solo se ha la forma giusta. */
    abstract fun isValid(state: List<Int>): Boolean

    /** Le caselle (o le isole) che violano una regola già adesso, senza guardare la soluzione. */
    open fun errors(state: List<Int>): Set<Int> = emptySet()

    /** Quanto è stato fatto, su quanto. */
    abstract fun progress(state: List<Int>): Pair<Int, Int>

    /** Prima corregge uno sbaglio, se c'è; altrimenti fa una mossa giusta. */
    abstract fun hint(state: List<Int>): Hint?

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(game: Game, line: String): Puzzle = when (game) {
            Game.REGINE -> json.decodeFromString(RawText.serializer(), line).let { Regine(it.n, it.r, it.s) }
            Game.SOLE_LUNA -> json.decodeFromString(RawText.serializer(), line).let { SoleLuna(it.n, it.g, it.h, it.v, it.s) }
            Game.SUDOKU -> json.decodeFromString(RawText.serializer(), line).let { Sudoku(it.g, it.s) }
            Game.PERCORSO -> json.decodeFromString(RawPath.serializer(), line).let { Percorso(it.n, it.c, it.w, it.s) }
            Game.RETTANGOLI -> json.decodeFromString(RawRects.serializer(), line).let { r ->
                Rettangoli(r.n, r.c, r.s.map { Rect(it[0], it[1], it[2], it[3]) })
            }
            Game.PONTI -> json.decodeFromString(RawBridges.serializer(), line).let { r ->
                Ponti(r.n, r.i.map { Island(it[0], it[1], it[2]) }, r.s)
            }
        }
    }
}

@Serializable private data class RawText(val n: Int, val r: String = "", val g: String = "", val h: String = "", val v: String = "", val s: String)
@Serializable private data class RawPath(val n: Int, val c: List<Int>, val w: String, val s: List<Int>)
@Serializable private data class RawRects(val n: Int, val c: List<Int>, val s: List<List<Int>>)
@Serializable private data class RawBridges(val n: Int, val i: List<List<Int>>, val s: List<List<Int>>)

fun List<Int>.with(index: Int, value: Int): List<Int> = toMutableList().also { it[index] = value }

/** Caselle: 0 vuota, 1 esclusa, 2 regina. */
class Regine(override val n: Int, regions: String, solution: String) : Puzzle() {
    val region: List<Int> = regions.map { it - 'A' }
    private val queens: Set<Int> = solution.mapIndexed { r, c -> r * n + (c - '0') }.toSet()
    override val initial = List(n * n) { EMPTY }
    override val solved = List(n * n) { if (it in queens) QUEEN else EMPTY }

    private fun placed(state: List<Int>) = state.indices.filter { state[it] == QUEEN }

    fun attacks(a: Int, b: Int): Boolean = a != b &&
        (a / n == b / n || a % n == b % n || region[a] == region[b] || (abs(a / n - b / n) <= 1 && abs(a % n - b % n) <= 1))

    /**
     * Le caselle libere che le regine già messe escludono da sole: riga, colonna e tutto attorno.
     * Si ricavano ogni volta e non si salvano: tolta la regina, spariscono.
     */
    fun autoExcluded(state: List<Int>): Set<Int> = placed(state).let { q ->
        state.indices.filter { c ->
            state[c] == EMPTY && q.any { c / n == it / n || c % n == it % n || (abs(c / n - it / n) <= 1 && abs(c % n - it % n) <= 1) }
        }.toSet()
    }

    /** Vuota, esclusa, regina. Una casella già esclusa in automatico ([auto]) passa subito alla regina. */
    fun next(state: List<Int>, cell: Int, auto: Boolean = false): List<Int> =
        state.with(cell, if (auto && cell in autoExcluded(state)) QUEEN else (state[cell] + 1) % 3)
    override fun isSolved(state: List<Int>) = placed(state).toSet() == queens
    override fun isValid(state: List<Int>) = state.size == n * n && state.all { it in 0..2 }
    override fun progress(state: List<Int>) = placed(state).size to n
    override fun errors(state: List<Int>): Set<Int> = placed(state).let { q -> q.filter { a -> q.any { attacks(a, it) } }.toSet() }

    override fun hint(state: List<Int>): Hint? {
        placed(state).firstOrNull { it !in queens }?.let { return Hint(state.with(it, EXCLUDED), "Una regina era al posto sbagliato: l'ho tolta.") }
        val cell = queens.firstOrNull { state[it] != QUEEN } ?: return null
        return Hint(state.with(cell, QUEEN), "Ho messo una regina nella riga ${cell / n + 1}.")
    }

    companion object {
        const val EMPTY = 0
        const val EXCLUDED = 1
        const val QUEEN = 2
    }
}

/** Caselle: 0 vuota, 1 sole, 2 luna. */
class SoleLuna(override val n: Int, given: String, private val right: String, private val below: String, solution: String) : Puzzle() {
    override val solved = solution.map { if (it == '1') SUN else MOON }
    override val initial = given.map { when (it) { '1' -> SUN; '0' -> MOON; else -> EMPTY } }
    fun isGiven(cell: Int) = initial[cell] != EMPTY

    /** Il segno verso destra o verso il basso: '=', 'x' oppure '.'. */
    fun signRight(cell: Int) = right[cell]
    fun signBelow(cell: Int) = below[cell]
    private val lines = List(n) { r -> List(n) { r * n + it } } + List(n) { c -> List(n) { it * n + c } }

    fun next(state: List<Int>, cell: Int): List<Int> = if (isGiven(cell)) state else state.with(cell, (state[cell] + 1) % 3)
    override fun isSolved(state: List<Int>) = state == solved
    override fun isValid(state: List<Int>) = state.size == n * n && state.all { it in 0..2 } && state.indices.all { !isGiven(it) || state[it] == initial[it] }
    override fun progress(state: List<Int>) = state.count { it != EMPTY } to n * n

    override fun errors(state: List<Int>): Set<Int> = buildSet {
        for (line in lines) {
            line.windowed(3).forEach { t -> if (state[t[0]] != EMPTY && t.all { state[it] == state[t[0]] }) addAll(t) }
            for (v in listOf(SUN, MOON)) line.filter { state[it] == v }.let { if (it.size > n / 2) addAll(it) }
        }
        for (cell in state.indices) for ((sign, other) in listOf(right[cell] to cell + 1, below[cell] to cell + n)) {
            if (sign == '.' || state[cell] == EMPTY || state[other] == EMPTY) continue
            if ((sign == '=') != (state[cell] == state[other])) { add(cell); add(other) }
        }
    }

    override fun hint(state: List<Int>): Hint? {
        state.indices.firstOrNull { state[it] != EMPTY && state[it] != solved[it] }
            ?.let { return Hint(state.with(it, solved[it]), "Riga ${it / n + 1}, colonna ${it % n + 1}: era sbagliata, l'ho corretta.") }
        val cell = state.indices.firstOrNull { state[it] == EMPTY } ?: return null
        return Hint(state.with(cell, solved[cell]), "Ho riempito riga ${cell / n + 1}, colonna ${cell % n + 1}.")
    }

    companion object {
        const val EMPTY = 0
        const val SUN = 1
        const val MOON = 2
    }
}

/** La partita è l'elenco delle caselle attraversate, a partire dal numero 1. */
class Percorso(override val n: Int, val numbers: List<Int>, private val walls: String, override val solved: List<Int>) : Puzzle() {
    override val initial = listOf(numbers.indexOf(1))
    private val last = numbers.max()

    fun wallRight(cell: Int) = (walls[cell] - '0') and 1 != 0
    fun wallBelow(cell: Int) = (walls[cell] - '0') and 2 != 0

    fun open(a: Int, b: Int): Boolean {
        val (x, y) = if (a < b) a to b else b to a
        return when {
            y - x == 1 && x / n == y / n -> !wallRight(x)
            y - x == n -> !wallBelow(x)
            else -> false
        }
    }

    private fun canAdd(path: List<Int>, cell: Int): Boolean {
        if (cell in path || !open(path.last(), cell)) return false
        val number = numbers[cell]
        if (number == 0) return true
        return number == path.maxOf { numbers[it] } + 1 && (number != last || path.size == n * n - 1)
    }

    /** Il numero da evidenziare: l'1 finché la linea non parte, poi il prossimo da raggiungere, null se sono finiti. */
    fun nextNumber(path: List<Int>): Int? = if (path.size == 1) 1 else (path.maxOf { numbers[it] } + 1).takeIf { it <= last }

    /** Appoggiando il dito sulla linea, tutto quello che viene dopo si cancella e si riparte da lì. */
    fun start(path: List<Int>, cell: Int): List<Int> =
        if (cell in path) path.subList(0, path.indexOf(cell) + 1).toList() else go(path, cell)

    /** Trascinando, porta la linea verso [cell], dritta fin dove può. Se ci è già passata resta com'è. */
    fun go(path: List<Int>, cell: Int): List<Int> {
        if (cell in path) return path
        val from = path.last()
        val step = when {
            from / n == cell / n -> if (cell > from) 1 else -1
            from % n == cell % n -> if (cell > from) n else -n
            else -> return path
        }
        val result = path.toMutableList()
        while (result.last() != cell && canAdd(result, result.last() + step)) result += result.last() + step
        return result
    }

    override fun isSolved(state: List<Int>) = state == solved
    override fun isValid(state: List<Int>): Boolean {
        if (state.isEmpty() || state.first() != initial.first() || state.any { it !in numbers.indices }) return false
        return (1 until state.size).all { canAdd(state.subList(0, it), state[it]) }
    }
    override fun progress(state: List<Int>) = state.size to n * n

    override fun hint(state: List<Int>): Hint? {
        val good = state.zip(solved).takeWhile { it.first == it.second }.size
        if (good < state.size) return Hint(solved.subList(0, good), "La linea aveva sbagliato strada: l'ho riportata all'ultimo punto giusto.")
        if (good == solved.size) return null
        return Hint(solved.subList(0, minOf(good + 3, solved.size)), "Ho allungato la linea nella direzione giusta.")
    }
}

/** Prima i 36 numeri (0 vuota), poi le 36 note, una per casella (un bit per numero). */
class Sudoku(given: String, solution: String) : Puzzle() {
    override val n = 6
    private val answer = solution.map { it - '0' }
    override val initial = given.map { if (it == '.') 0 else it - '0' } + List(CELLS) { 0 }
    override val solved = answer + List(CELLS) { 0 }
    fun isGiven(cell: Int) = initial[cell] != 0
    private fun box(cell: Int) = cell / n / 2 * 2 + cell % n / 3
    private fun sees(a: Int, b: Int) = a != b && (a / n == b / n || a % n == b % n || box(a) == box(b))

    fun put(state: List<Int>, cell: Int, digit: Int): List<Int> {
        if (isGiven(cell)) return state
        val value = if (state[cell] == digit) 0 else digit
        val result = state.toMutableList()
        result[cell] = value
        result[CELLS + cell] = 0
        // la nota dello stesso numero non serve più nelle caselle collegate
        if (value != 0) for (o in 0 until CELLS) if (sees(cell, o)) result[CELLS + o] = result[CELLS + o] and (1 shl value).inv()
        return result
    }

    fun note(state: List<Int>, cell: Int, digit: Int): List<Int> =
        if (isGiven(cell) || state[cell] != 0) state else state.with(CELLS + cell, state[CELLS + cell] xor (1 shl digit))

    fun clear(state: List<Int>, cell: Int): List<Int> =
        if (isGiven(cell)) state else state.with(cell, 0).with(CELLS + cell, 0)

    override fun isSolved(state: List<Int>) = state.subList(0, CELLS) == answer
    override fun isValid(state: List<Int>) = state.size == 2 * CELLS && state.subList(0, CELLS).all { it in 0..6 } &&
        (0 until CELLS).all { !isGiven(it) || state[it] == initial[it] }
    override fun progress(state: List<Int>) = (0 until CELLS).count { state[it] != 0 } to CELLS
    override fun errors(state: List<Int>): Set<Int> =
        (0 until CELLS).filter { a -> state[a] != 0 && (0 until CELLS).any { state[it] == state[a] && sees(a, it) } }.toSet()

    override fun hint(state: List<Int>): Hint? {
        (0 until CELLS).firstOrNull { state[it] != 0 && state[it] != answer[it] }
            ?.let { return Hint(put(state, it, answer[it]), "Riga ${it / n + 1}, colonna ${it % n + 1}: era sbagliata, l'ho corretta.") }
        val cell = (0 until CELLS).firstOrNull { state[it] == 0 } ?: return null
        return Hint(put(state, cell, answer[cell]), "Riga ${cell / n + 1}, colonna ${cell % n + 1}: ci va il ${answer[cell]}.")
    }

    companion object { const val CELLS = 36 }
}

data class Rect(val row: Int, val column: Int, val height: Int, val width: Int) {
    val area get() = height * width
    fun contains(r: Int, c: Int) = r in row until row + height && c in column until column + width
    /** Hanno un pezzo di lato in comune, o anche solo un angolo. */
    fun touches(o: Rect) = row <= o.row + o.height && o.row <= row + height && column <= o.column + o.width && o.column <= column + width
    fun overlaps(o: Rect) = row < o.row + o.height && o.row < row + height && column < o.column + o.width && o.column < column + width
}

/** Quattro interi per ogni rettangolo disegnato: riga, colonna, altezza, larghezza. */
class Rettangoli(override val n: Int, val numbers: List<Int>, private val answer: List<Rect>) : Puzzle() {
    override val initial = emptyList<Int>()
    override val solved = encode(answer)

    fun rects(state: List<Int>): List<Rect> = state.chunked(4).map { Rect(it[0], it[1], it[2], it[3]) }
    private fun encode(rects: List<Rect>) = rects.flatMap { listOf(it.row, it.column, it.height, it.width) }

    /** Un solo numero dentro, uguale al numero di caselle. */
    fun fits(rect: Rect): Boolean =
        numbers.indices.filter { numbers[it] != 0 && rect.contains(it / n, it % n) }.let { it.size == 1 && numbers[it[0]] == rect.area }

    /**
     * Un colore (da 0 a [COLORS] - 1) per ogni numero, e quindi per ogni rettangolo: tutti diversi finché
     * bastano, poi si ripetono solo tra rettangoli che nella soluzione non si toccano.
     */
    private val colors: Map<Int, Int> = buildMap {
        val given = mutableListOf<Pair<Rect, Int>>()
        for (r in answer) {
            val near = given.filter { it.first.touches(r) }.map { it.second }.toSet()
            val color = (0 until COLORS).filter { it !in near }.minBy { c -> given.count { it.second == c } }
            given += r to color
            put(numbers.indices.first { numbers[it] != 0 && r.contains(it / n, it % n) }, color)
        }
    }

    /** Il colore del numero in [cell]. */
    fun color(cell: Int): Int? = colors[cell]

    /** Il colore di un rettangolo disegnato: quello del suo numero, null se non ne contiene esattamente uno. */
    fun color(rect: Rect): Int? = colors.keys.filter { rect.contains(it / n, it % n) }.singleOrNull()?.let(colors::get)

    /** Un rettangolo nuovo non può coprire quelli già fatti: in quel caso non succede niente. */
    fun add(state: List<Int>, rect: Rect): List<Int> = rects(state).let { all -> if (all.any { it.overlaps(rect) }) state else encode(all + rect) }

    /**
     * Il rettangolo che si disegna trascinando da [from] a [to]: se ne incontra altri si ferma prima,
     * prendendo più caselle che può. Null se si parte da dentro un rettangolo già fatto.
     */
    fun draw(state: List<Int>, from: Int, to: Int): Rect? {
        val others = rects(state)
        fun rect(row: Int, column: Int) =
            Rect(minOf(from / n, row), minOf(from % n, column), abs(from / n - row) + 1, abs(from % n - column) + 1)
        fun between(a: Int, b: Int) = if (a <= b) a..b else b..a
        return between(from / n, to / n).flatMap { r -> between(from % n, to % n).map { c -> rect(r, c) } }
            .filter { r -> others.none { it.overlaps(r) } }
            .maxByOrNull { it.area }
    }
    fun removeAt(state: List<Int>, cell: Int): List<Int> = encode(rects(state).filterNot { it.contains(cell / n, cell % n) })

    override fun isSolved(state: List<Int>) = rects(state).toSet() == answer.toSet()
    override fun isValid(state: List<Int>): Boolean {
        if (state.size % 4 != 0) return false
        val all = rects(state)
        return all.all { it.row >= 0 && it.column >= 0 && it.height > 0 && it.width > 0 && it.row + it.height <= n && it.column + it.width <= n } &&
            all.indices.all { i -> (0 until i).none { all[i].overlaps(all[it]) } }
    }
    override fun progress(state: List<Int>) = rects(state).count(::fits) to answer.size

    override fun hint(state: List<Int>): Hint? {
        val now = rects(state)
        now.firstOrNull { it !in answer }?.let { return Hint(encode(now - it), "Un rettangolo non era quello giusto: l'ho tolto.") }
        val missing = answer.firstOrNull { it !in now } ?: return null
        return Hint(encode(now + missing), "Ho disegnato un rettangolo da ${missing.area}.")
    }

    companion object { const val COLORS = 12 }
}

data class Island(val row: Int, val column: Int, val bridges: Int)
data class Link(val a: Int, val b: Int)

/** Un intero per ogni coppia di isole che si vedono: 0, 1 o 2 ponti. */
class Ponti(override val n: Int, val islands: List<Island>, solution: List<List<Int>>) : Puzzle() {
    val links: List<Link> = buildList {
        for (a in islands.indices) for (b in islands.indices) {
            val p = islands[a]
            val q = islands[b]
            val sees = (p.row == q.row && p.column < q.column && islands.none { it.row == p.row && it.column in p.column + 1 until q.column }) ||
                (p.column == q.column && p.row < q.row && islands.none { it.column == p.column && it.row in p.row + 1 until q.row })
            if (sees) add(Link(a, b))
        }
    }
    override val initial = List(links.size) { 0 }
    override val solved = links.map { l -> solution.firstOrNull { it[0] == l.a && it[1] == l.b }?.get(2) ?: 0 }

    private fun horizontal(link: Link) = islands[link.a].row == islands[link.b].row

    fun crosses(first: Link, second: Link): Boolean {
        if (horizontal(first) == horizontal(second)) return false
        val (h, v) = if (horizontal(first)) first to second else second to first
        val row = islands[h.a].row
        val column = islands[v.a].column
        return column > islands[h.a].column && column < islands[h.b].column && row > islands[v.a].row && row < islands[v.b].row
    }

    fun count(state: List<Int>, island: Int) = links.indices.sumOf { if (links[it].a == island || links[it].b == island) state[it] else 0 }

    /** Il collegamento che parte da [island] in una direzione, se c'è. */
    fun linkFrom(island: Int, dRow: Int, dColumn: Int): Int = links.indexOfFirst { l ->
        val other = when (island) { l.a -> l.b; l.b -> l.a; else -> return@indexOfFirst false }
        val p = islands[island]
        val q = islands[other]
        (q.row - p.row).coerceIn(-1, 1) == dRow && (q.column - p.column).coerceIn(-1, 1) == dColumn
    }

    /** Un ponte in più; dopo il secondo si torna a nessuno. Se incrocia un altro ponte non succede niente. */
    fun next(state: List<Int>, link: Int): List<Int> {
        if (state[link] == 0 && links.indices.any { state[it] > 0 && crosses(links[it], links[link]) }) return state
        return state.with(link, (state[link] + 1) % 3)
    }

    override fun isSolved(state: List<Int>) = state == solved
    override fun isValid(state: List<Int>) = state.size == links.size && state.all { it in 0..2 } &&
        links.indices.all { a -> (0 until a).none { state[a] > 0 && state[it] > 0 && crosses(links[a], links[it]) } }
    override fun progress(state: List<Int>) = islands.indices.count { count(state, it) == islands[it].bridges } to islands.size
    override fun errors(state: List<Int>): Set<Int> = islands.indices.filter { count(state, it) > islands[it].bridges }.toSet()

    override fun hint(state: List<Int>): Hint? {
        state.indices.firstOrNull { state[it] > solved[it] }
            ?.let { return Hint(state.with(it, solved[it]), "Un ponte non andava lì: l'ho tolto.") }
        val link = state.indices.firstOrNull { state[it] < solved[it] } ?: return null
        return Hint(state.with(link, solved[link]), if (solved[link] == 2) "Ho messo un ponte doppio." else "Ho messo un ponte.")
    }
}
