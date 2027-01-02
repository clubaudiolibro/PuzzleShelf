package it.clubaudiolibro.puzzleshelf.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import it.clubaudiolibro.puzzleshelf.core.*
import it.clubaudiolibro.puzzleshelf.data.Store
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
fun PlayScreen(store: Store, game: Game, number: Int, onBack: () -> Unit, onHome: () -> Unit, onGallery: (Picture) -> Unit, onNext: (Int) -> Unit) {
    val puzzle = remember(game, number) { store.puzzle(game, number) }
    val record = store.progress.record(game, number)
    // una partita ripristinata da un file potrebbe non avere la forma giusta
    val open = record.state.isNotEmpty() && puzzle.isValid(record.state)
    val finished = record.done && record.state.isEmpty()
    var replaying by remember(puzzle) { mutableStateOf(false) }
    val over = finished && !replaying
    val state = if (open) record.state else if (over) puzzle.solved else puzzle.initial

    var history by remember(puzzle) { mutableStateOf(emptyList<List<Int>>()) }
    var message by remember(puzzle) { mutableStateOf<String?>(null) }
    var selected by remember(puzzle) { mutableStateOf<Int?>(null) }
    var notes by remember(puzzle) { mutableStateOf(false) }
    var help by rememberSaveable(puzzle) { mutableStateOf(false) }

    LaunchedEffect(puzzle) { store.update { it.opened(game, number) } }

    // il tempo corre solo con la partita davanti agli occhi
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(puzzle, over, help) {
        if (!over && !help) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = SystemClock.elapsedRealtime()
            while (true) {
                delay(1000)
                val now = SystemClock.elapsedRealtime()
                val elapsed = now - last
                store.tick { it.timed(game, number, elapsed) }
                last = now
            }
        }
    }

    fun change(next: List<Int>, hint: Boolean = false, undoable: Boolean = true) {
        if (over || next == state) return
        if (undoable) history = history + listOf(state)
        if (!hint) message = null
        val solved = puzzle.isSolved(next)
        store.update { p ->
            val saved = if (next == puzzle.initial && !record.done) emptyList() else next
            val played = p.played(game, number, saved, hint)
            if (solved) played.completed(game, number, LocalDate.now()) else played
        }
        if (solved) {
            replaying = false
            history = emptyList()
            message = null
            store.save()
        }
    }

    fun restart() {
        message = null
        if (over) {
            replaying = true
            history = emptyList()
            store.update { it.replayed(game, number, puzzle.initial) }
        } else {
            change(puzzle.initial)
        }
    }

    if (help) return RulesScreen(game) { help = false }
    Column(Modifier.fillMaxSize().padding(horizontal = Linea.margin), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            TopBar("${game.title} $number", Format.clock(record.ms), game.color, { help = true }, onBack)
            val (done, total) = puzzle.progress(state)
            Row(Modifier.fillMaxWidth().height(36.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Label(Tier.of(number).title, 16, color = Linea.muted)
                Label(if (over) "Completato" else "$done / $total", 20, weight = Extra, color = game.color)
            }
            Spacer(Modifier.height(8.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f, fill = false), Alignment.TopCenter) {
                val side = minOf(maxWidth, maxHeight, 560.dp)
                GameBoard(
                    puzzle, state, enabled = !over,
                    selected = selected, onSelect = { selected = it }, onChange = { change(it) }, modifier = Modifier.width(side),
                    autoExclude = store.progress.autoExclude,
                )
            }
            Spacer(Modifier.height(16.dp))
            if (over) {
                Outcome(record, game)
            } else {
                if (puzzle is Regine) {
                    AutoExclude(store.progress.autoExclude, game) { on -> store.update { it.copy(autoExclude = on) } }
                    Spacer(Modifier.height(12.dp))
                }
                if (puzzle is Sudoku) {
                    Keypad(
                        notes, game, onNotes = { notes = !notes },
                        onDigit = { d -> selected?.let { change(if (notes) puzzle.note(state, it, d) else puzzle.put(state, it, d)) } },
                        onClear = { selected?.let { change(puzzle.clear(state, it)) } },
                    )
                    Spacer(Modifier.height(14.dp))
                }
                Label(message ?: game.rule, 16, Modifier.fillMaxWidth(), color = if (message == null) Linea.muted else Linea.ink, line = 22)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (over) {
            NewPiece(Gallery(store.progress, LocalDate.now()).waiting, onGallery)
            val next = store.progress.next(game, after = number)
            if (store.progress.record(game, next).status != Status.COMPLETATO) MainButton("Vai al $next", game.color) { onNext(next) }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                PlainButton("Rigioca", Modifier.weight(1f)) { restart() }
                PlainButton("Home", Modifier.weight(1f), onClick = onHome)
            }
        } else {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
                Tool("Annulla", Icons.undo, history.isNotEmpty()) {
                    val before = history.last()
                    history = history.dropLast(1)
                    message = null
                    change(before, undoable = false)
                }
                Tool("Aiuto", Icons.hint, true) {
                    puzzle.hint(state)?.let { message = it.message; change(it.state, hint = true) }
                }
                Tool("Da capo", Icons.again, state != puzzle.initial) { restart() }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

/** A puzzle finito: i pezzi appena vinti, da andare a mettere. */
@Composable
private fun NewPiece(waiting: List<Achievement>, onGallery: (Picture) -> Unit) {
    val first = waiting.firstOrNull() ?: return
    Row(
        Modifier.fillMaxWidth().border(3.dp, Linea.accent).clickable(role = Role.Button) { onGallery(Picture.of(first)) }.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PieceMark(Modifier.size(38.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Label(if (waiting.size == 1) "Nuovo pezzo!" else "${waiting.size} nuovi pezzi!", 18, weight = Extra, color = Linea.accent)
            Label(if (waiting.size == 1) first.text else "Tocca per metterli nella galleria", 14, color = Linea.muted)
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun Outcome(record: Record, game: Game) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
    Figure(Format.clock(record.ms), "tempo", Modifier.weight(1f), game.color, size = 34)
    Figure(if (record.bestMs > 0) Format.clock(record.bestMs) else "–", "record senza aiuti", Modifier.weight(1f), size = 34)
    Figure("${record.hints}", if (record.hints == 1) "aiuto" else "aiuti", Modifier.weight(1f), size = 34)
}

@Composable
private fun AutoExclude(on: Boolean, game: Game, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange), verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).padding(end = 12.dp)) {
        Label("Escludi in automatico", 16, weight = Semi)
        Label("riga, colonna e caselle attorno alla corona", 14, color = Linea.muted)
    }
    Switch(on, null, colors = SwitchDefaults.colors(checkedTrackColor = game.color, uncheckedTrackColor = Linea.paper, uncheckedThumbColor = Linea.muted, uncheckedBorderColor = Linea.muted))
}

@Composable
private fun RowScope.Tool(text: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    val color = if (enabled) Linea.ink else Linea.muted
    Column(
        Modifier.weight(1f).height(70.dp).topLine(enabled, if (enabled) Linea.ink else Linea.faint, 2.dp)
            .clickable(enabled, role = Role.Button, onClick = onClick),
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = color)
        Spacer(Modifier.height(4.dp))
        Label(text, 15, weight = Semi, color = color)
    }
}

@Composable
private fun Keypad(notes: Boolean, game: Game, onNotes: () -> Unit, onDigit: (Int) -> Unit, onClear: () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (d in 1..6) Box(
            Modifier.weight(1f).height(52.dp).border(2.dp, Linea.ink).clickable(role = Role.Button) { onDigit(d) }, Alignment.Center,
        ) { Label("$d", if (notes) 16 else 24, weight = Extra) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.weight(1f).height(46.dp).background(if (notes) game.color else Linea.paper).border(2.dp, if (notes) game.color else Linea.ink).clickable(role = Role.Button, onClick = onNotes),
            Alignment.Center,
        ) { Label(if (notes) "Note attive" else "Note", 16, weight = Semi, color = if (notes) Linea.paper else Linea.ink) }
        Box(Modifier.weight(1f).height(46.dp).border(2.dp, Linea.ink).clickable(role = Role.Button, onClick = onClear), Alignment.Center) {
            Label("Cancella", 16, weight = Semi)
        }
    }
}
