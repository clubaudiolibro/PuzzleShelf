package it.clubaudiolibro.puzzleshelf.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.puzzleshelf.core.*
import kotlin.math.abs
import kotlin.math.floor

/** Gli sbagli si vedono in negativo: casella nera. Il rosso resta solo per le tue mosse. */
private val wrong = Linea.ink

/** Una tavola: coordinate in caselle, [measurer] per i numeri. */
private class Pen(val scope: DrawScope, val n: Int, private val measurer: TextMeasurer) {
    val cell = scope.size.width / n
    fun corner(i: Int) = Offset(i % n * cell, i / n * cell)
    fun center(i: Int) = corner(i) + Offset(cell / 2, cell / 2)
    fun center(row: Int, column: Int) = Offset((column + .5f) * cell, (row + .5f) * cell)
    fun fill(i: Int, color: Color) = scope.drawRect(color, corner(i), Size(cell, cell))
    fun line(a: Offset, b: Offset, width: Float, color: Color = Linea.ink) = scope.drawLine(color, a, b, width, StrokeCap.Square)

    fun number(text: String, at: Offset, scale: Float, color: Color = Linea.ink, weight: FontWeight = Semi) = with(scope) {
        val style = TextStyle(fontFamily = Archivo, fontWeight = weight, fontSize = (cell * scale).toSp(), color = color)
        val t = measurer.measure(text, style)
        drawText(t, topLeft = at - Offset(t.size.width / 2f, t.size.height / 2f))
    }

    fun grid(thin: Float) {
        for (i in 1 until n) {
            line(Offset(i * cell, 0f), Offset(i * cell, n * cell), thin, Color(0xFF8A8A8A))
            line(Offset(0f, i * cell), Offset(n * cell, i * cell), thin, Color(0xFF8A8A8A))
        }
    }

    fun frame(width: Float) = scope.drawRect(Linea.ink, Offset(width / 2, width / 2), Size(n * cell - width, n * cell - width), style = Stroke(width))
}

/**
 * Tavola quadrata che riceve il dito. Durante il gesto la mossa è una bozza ([start], [move]);
 * alla fine [end] dice com'è andata: la partita cambia una volta sola, e "Annulla" la toglie tutta.
 */
@Composable
private fun Board(
    n: Int, description: String, enabled: Boolean, modifier: Modifier,
    start: (Offset) -> Unit, move: (Offset) -> Unit, end: (moved: Boolean) -> Unit, draw: Pen.() -> Unit,
) {
    val measurer = rememberTextMeasurer(96)
    val onStart by rememberUpdatedState(start)
    val onMove by rememberUpdatedState(move)
    val onEnd by rememberUpdatedState(end)
    val touch = if (!enabled) Modifier else Modifier.pointerInput(n) {
        val unit = size.width.toFloat() / n
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            onStart(down.position / unit)
            var moved = false
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                if (moved) onMove(change.position / unit)
                val up = change.changedToUp()
                change.consume()
                if (up || !change.pressed) break
            }
            onEnd(moved)
        }
    }
    Canvas(modifier.fillMaxWidth().aspectRatio(1f).clipToBounds().semantics { contentDescription = description }.then(touch)) {
        Pen(this, n, measurer).draw()
    }
}

private fun cellAt(p: Offset, n: Int): Int? {
    val column = floor(p.x).toInt()
    val row = floor(p.y).toInt()
    return if (row in 0 until n && column in 0 until n) row * n + column else null
}

@Composable
fun GameBoard(
    puzzle: Puzzle, state: List<Int>, errors: Set<Int>, enabled: Boolean, selected: Int?,
    onSelect: (Int) -> Unit, onChange: (List<Int>) -> Unit, modifier: Modifier = Modifier,
) = when (puzzle) {
    is Regine -> RegineBoard(puzzle, state, errors, enabled, onChange, modifier)
    is SoleLuna -> SoleLunaBoard(puzzle, state, errors, enabled, onChange, modifier)
    is Percorso -> PercorsoBoard(puzzle, state, enabled, onChange, modifier)
    is Sudoku -> SudokuBoard(puzzle, state, errors, enabled, selected, onSelect, modifier)
    is Rettangoli -> RettangoliBoard(puzzle, state, enabled, onChange, modifier)
    is Ponti -> PontiBoard(puzzle, state, errors, enabled, onChange, modifier)
}

/** Nove fondi ben diversi tra loro, tra grigi e trame. */
private fun Pen.zone(i: Int, kind: Int) = with(scope) {
    val at = corner(i)
    val base = when (kind) { 1 -> Color(0xFFD2D2D2); 5 -> Color(0xFFA6A6A6); 3 -> Color(0xFFE9E9E9); else -> Linea.paper }
    drawRect(base, at, Size(cell, cell))
    val mark = Color(0xFF9A9A9A)
    val gap = cell / 6
    val w = 1.dp.toPx()
    clipRect(at.x, at.y, at.x + cell, at.y + cell) {
        when (kind) {
            2 -> for (k in 0..12) drawLine(mark, at + Offset(k * gap, 0f), at + Offset(k * gap - cell, cell), w)
            7 -> for (k in -6..6) drawLine(mark, at + Offset(k * gap, 0f), at + Offset(k * gap + cell, cell), w)
            6 -> for (k in 0..5) drawLine(mark, at + Offset(0f, (k + .5f) * gap), at + Offset(cell, (k + .5f) * gap), w)
            8 -> for (k in 0..5) drawLine(mark, at + Offset((k + .5f) * gap, 0f), at + Offset((k + .5f) * gap, cell), w)
            4 -> for (a in 0..4) for (b in 0..4) drawCircle(mark, w * 1.1f, at + Offset((a + .5f) * cell / 5, (b + .5f) * cell / 5))
        }
    }
}

@Composable
private fun RegineBoard(p: Regine, state: List<Int>, errors: Set<Int>, enabled: Boolean, onChange: (List<Int>) -> Unit, modifier: Modifier) {
    var draft by remember(p) { mutableStateOf<List<Int>?>(null) }
    var first by remember(p) { mutableStateOf<Int?>(null) }
    val now by rememberUpdatedState(state)
    fun exclude(cell: Int?) {
        val s = draft ?: now
        if (cell != null && s[cell] == Regine.EMPTY) draft = s.with(cell, Regine.EXCLUDED)
    }
    Board(
        p.n, "Tavola di Regine", enabled, modifier,
        start = { first = cellAt(it, p.n); draft = null },
        // trascinando si segnano le caselle escluse
        move = { exclude(first); exclude(cellAt(it, p.n)) },
        end = { moved -> val c = first; if (moved) draft?.let(onChange) else if (c != null) onChange(p.next(now, c)); draft = null },
    ) {
        val s = draft ?: state
        val thin = cell * .02f
        val thick = cell * .075f
        for (i in s.indices) if (i in errors) fill(i, wrong) else zone(i, p.region[i])
        grid(thin)
        for (i in s.indices) {
            val c = corner(i)
            if (i % n < n - 1 && p.region[i] != p.region[i + 1]) line(c + Offset(cell, 0f), c + Offset(cell, cell), thick)
            if (i / n < n - 1 && p.region[i] != p.region[i + n]) line(c + Offset(0f, cell), c + Offset(cell, cell), thick)
        }
        frame(thick)
        for (i in s.indices) when (s[i]) {
            Regine.QUEEN -> { scope.drawCircle(Linea.paper, cell * .32f, center(i)); scope.drawCircle(Linea.accent, cell * .27f, center(i)) }
            Regine.EXCLUDED -> { scope.drawCircle(Linea.paper, cell * .12f, center(i)); scope.drawCircle(Linea.ink, cell * .07f, center(i)) }
        }
    }
}

@Composable
private fun SoleLunaBoard(p: SoleLuna, state: List<Int>, errors: Set<Int>, enabled: Boolean, onChange: (List<Int>) -> Unit, modifier: Modifier) {
    var first by remember(p) { mutableStateOf<Int?>(null) }
    Board(
        p.n, "Tavola di Sole e Luna", enabled, modifier,
        start = { first = cellAt(it, p.n) }, move = {},
        end = { moved -> first?.takeIf { !moved }?.let { onChange(p.next(state, it)) } },
    ) {
        for (i in state.indices) fill(i, if (i in errors) wrong else if (p.isGiven(i)) Linea.given else Linea.paper)
        grid(cell * .02f)
        frame(cell * .075f)
        for (i in state.indices) {
            val color = if (i in errors) Linea.paper else if (p.isGiven(i)) Linea.ink else Linea.accent
            when (state[i]) {
                SoleLuna.SUN -> scope.drawCircle(color, cell * .27f, center(i))
                SoleLuna.MOON -> scope.drawCircle(color, cell * .235f, center(i), style = Stroke(cell * .07f))
            }
        }
        fun sign(kind: Char, at: Offset) {
            if (kind == '.') return
            val r = cell * .16f
            val a = r * .45f
            val w = cell * .035f
            scope.drawCircle(Linea.paper, r, at)
            scope.drawCircle(Linea.ink, r, at, style = Stroke(cell * .025f))
            if (kind == '=') {
                line(at + Offset(-a, -a * .6f), at + Offset(a, -a * .6f), w)
                line(at + Offset(-a, a * .6f), at + Offset(a, a * .6f), w)
            } else {
                line(at + Offset(-a, -a), at + Offset(a, a), w)
                line(at + Offset(a, -a), at + Offset(-a, a), w)
            }
        }
        for (i in state.indices) {
            sign(p.signRight(i), center(i) + Offset(cell / 2, 0f))
            sign(p.signBelow(i), center(i) + Offset(0f, cell / 2))
        }
    }
}

@Composable
private fun PercorsoBoard(p: Percorso, state: List<Int>, enabled: Boolean, onChange: (List<Int>) -> Unit, modifier: Modifier) {
    var draft by remember(p) { mutableStateOf<List<Int>?>(null) }
    val now by rememberUpdatedState(state)
    fun go(at: Offset) { cellAt(at, p.n)?.let { draft = p.go(draft ?: now, it) } }
    Board(
        p.n, "Tavola di Percorso", enabled, modifier,
        start = { draft = null; go(it) }, move = ::go,
        end = { draft?.let(onChange); draft = null },
    ) {
        val s = draft ?: state
        scope.drawRect(Linea.paper)
        grid(cell * .02f)
        frame(cell * .075f)
        val path = Path()
        s.forEachIndexed { i, c -> center(c).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
        scope.drawPath(path, Linea.accent, style = Stroke(cell * .32f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        scope.drawCircle(Linea.accent, cell * .2f, center(s.last()))
        for (i in p.numbers.indices) {
            val c = corner(i)
            val w = cell * .13f
            if (p.wallRight(i)) line(c + Offset(cell, w / 2), c + Offset(cell, cell - w / 2), w)
            if (p.wallBelow(i)) line(c + Offset(w / 2, cell), c + Offset(cell - w / 2, cell), w)
        }
        for (i in p.numbers.indices) if (p.numbers[i] != 0) {
            scope.drawCircle(Linea.ink, cell * .32f, center(i))
            number("${p.numbers[i]}", center(i), .36f, Linea.paper, Extra)
        }
    }
}

@Composable
private fun SudokuBoard(p: Sudoku, state: List<Int>, errors: Set<Int>, enabled: Boolean, selected: Int?, onSelect: (Int) -> Unit, modifier: Modifier) {
    Board(
        p.n, "Tavola di Mini Sudoku", enabled, modifier,
        start = { at -> cellAt(at, p.n)?.let(onSelect) }, move = {}, end = {},
    ) {
        val same = selected?.let { state[it] }?.takeIf { it != 0 }
        for (i in 0 until Sudoku.CELLS) fill(i, if (i in errors) wrong else if (same != null && state[i] == same) Linea.track else Linea.paper)
        grid(cell * .02f)
        val thick = cell * .06f
        line(Offset(3 * cell, 0f), Offset(3 * cell, 6 * cell), thick)
        for (r in listOf(2, 4)) line(Offset(0f, r * cell), Offset(6 * cell, r * cell), thick)
        frame(cell * .075f)
        for (i in 0 until Sudoku.CELLS) {
            val color = if (i in errors) Linea.paper else if (p.isGiven(i)) Linea.ink else Linea.accent
            if (state[i] != 0) number("${state[i]}", center(i), .54f, color)
            else for (d in 1..6) if (state[Sudoku.CELLS + i] shr d and 1 == 1) {
                number("$d", center(i) + Offset(((d - 1) % 3 - 1) * cell * .27f, ((d - 1) / 3 - .5f) * cell * .4f), .25f, Linea.accent)
            }
        }
        if (selected != null && enabled) {
            val w = cell * .08f
            scope.drawRect(Linea.accent, corner(selected) + Offset(w / 2, w / 2), Size(cell - w, cell - w), style = Stroke(w))
        }
    }
}

@Composable
private fun RettangoliBoard(p: Rettangoli, state: List<Int>, enabled: Boolean, onChange: (List<Int>) -> Unit, modifier: Modifier) {
    var from by remember(p) { mutableStateOf<Int?>(null) }
    var draft by remember(p) { mutableStateOf<Rect?>(null) }
    fun rect(a: Int, b: Int): Rect {
        val rows = listOf(a / p.n, b / p.n).sorted()
        val columns = listOf(a % p.n, b % p.n).sorted()
        return Rect(rows[0], columns[0], rows[1] - rows[0] + 1, columns[1] - columns[0] + 1)
    }
    Board(
        p.n, "Tavola di Rettangoli", enabled, modifier,
        start = { from = cellAt(it, p.n); draft = null },
        move = { at ->
            // il dito può uscire dalla tavola: conta la casella più vicina
            val b = cellAt(Offset(at.x.coerceIn(0f, p.n - .01f), at.y.coerceIn(0f, p.n - .01f)), p.n)
            val a = from
            if (a != null && b != null) draft = rect(a, b)
        },
        end = { moved ->
            val r = draft
            val a = from
            if (moved && r != null) { if (r.area > 1) onChange(p.add(state, r)) } else if (!moved && a != null) onChange(p.removeAt(state, a))
            draft = null
        },
    ) {
        scope.drawRect(Linea.paper)
        val gap = cell * .06f
        fun area(r: Rect) = Offset(r.column * cell, r.row * cell) to Size(r.width * cell, r.height * cell)
        fun box(r: Rect, fill: Color?, border: Color) {
            val (at, size) = area(r)
            val inner = Size(size.width - 2 * gap, size.height - 2 * gap)
            if (fill != null) scope.drawRect(fill, at + Offset(gap, gap), inner)
            scope.drawRect(border, at + Offset(gap, gap), inner, style = Stroke(cell * .06f))
        }
        grid(cell * .02f)
        // giusto per numero di caselle: pieno e nero; altrimenti solo il contorno rosso
        for (r in p.rects(state)) if (p.fits(r)) box(r, Color(0xFFDADADA), Linea.ink) else box(r, Linea.paper, Linea.accent)
        draft?.let { box(it, Linea.accent.copy(alpha = .15f), Linea.accent) }
        frame(cell * .075f)
        for (i in p.numbers.indices) if (p.numbers[i] != 0) number("${p.numbers[i]}", center(i), .46f)
        draft?.let { r ->
            val (at, size) = area(r)
            val c = at + Offset(size.width / 2, size.height / 2)
            scope.drawRoundRect(Linea.accent, c - Offset(cell * .32f, cell * .26f), Size(cell * .64f, cell * .52f), CornerRadius(cell * .1f))
            number("${r.area}", c, .36f, Linea.paper, Extra)
        }
    }
}

@Composable
private fun PontiBoard(p: Ponti, state: List<Int>, errors: Set<Int>, enabled: Boolean, onChange: (List<Int>) -> Unit, modifier: Modifier) {
    var from by remember(p) { mutableStateOf(Offset.Zero) }
    var to by remember(p) { mutableStateOf<Offset?>(null) }
    fun centerOf(i: Int) = p.islands[i].let { Offset(it.column + .5f, it.row + .5f) }
    fun near(at: Offset): Int? = p.islands.indices.minByOrNull { (centerOf(it) - at).getDistance() }?.takeIf { (centerOf(it) - at).getDistance() < .75f }

    /** Trascinando da un'isola: il collegamento in quella direzione. */
    fun dragged(): Int? {
        val island = near(from) ?: return null
        val d = (to ?: return null) - centerOf(island)
        if (d.getDistance() < .5f) return null
        val link = if (abs(d.x) > abs(d.y)) p.linkFrom(island, 0, if (d.x > 0) 1 else -1) else p.linkFrom(island, if (d.y > 0) 1 else -1, 0)
        return link.takeIf { it >= 0 }
    }

    /** Toccando tra due isole: il collegamento più vicino al dito. */
    fun tapped(): Int? {
        fun distance(l: Link): Float {
            val a = centerOf(l.a)
            val b = centerOf(l.b)
            return (Offset(from.x.coerceIn(a.x, b.x), from.y.coerceIn(a.y, b.y)) - from).getDistance()
        }
        // un ponte già fatto vince su uno possibile che gli passa sopra
        return p.links.indices.filter { distance(p.links[it]) < .45f }
            .minByOrNull { distance(p.links[it]) - if (state[it] > 0) .3f else 0f }
    }
    Board(
        p.n, "Tavola di Ponti", enabled, modifier,
        start = { from = it; to = null }, move = { to = it },
        end = { moved -> (if (moved) dragged() else tapped())?.let { onChange(p.next(state, it)) }; to = null },
    ) {
        for (i in 0 until n * n) scope.drawCircle(Color(0xFFA0A0A0), cell * .035f, center(i))
        val width = cell * .075f
        fun bridge(l: Link, count: Int, color: Color) {
            val a = center(p.islands[l.a].row, p.islands[l.a].column)
            val b = center(p.islands[l.b].row, p.islands[l.b].column)
            val side = if (a.y == b.y) Offset(0f, cell * .1f) else Offset(cell * .1f, 0f)
            if (count == 1) line(a, b, width, color) else if (count == 2) { line(a + side, b + side, width, color); line(a - side, b - side, width, color) }
        }
        p.links.forEachIndexed { i, l -> bridge(l, state[i], Linea.ink) }
        dragged()?.let { bridge(p.links[it], 1, Linea.accent) }
        p.islands.forEachIndexed { i, island ->
            val at = center(island.row, island.column)
            val full = p.count(state, i) == island.bridges
            val fill = if (i in errors) Linea.accent else if (full) Linea.ink else Linea.paper
            scope.drawCircle(fill, cell * .38f, at)
            scope.drawCircle(if (i in errors) Linea.accent else Linea.ink, cell * .38f, at, style = Stroke(cell * .055f))
            number("${island.bridges}", at, .42f, if (full || i in errors) Linea.paper else Linea.ink, Extra)
        }
    }
}
