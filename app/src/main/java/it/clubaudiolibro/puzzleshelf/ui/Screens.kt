package it.clubaudiolibro.puzzleshelf.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.puzzleshelf.core.*
import it.clubaudiolibro.puzzleshelf.data.Store
import java.time.LocalDate

@Composable
fun HomeScreen(store: Store, onOpen: (Game) -> Unit, onPlay: (Game, Int) -> Unit) {
    val progress = store.progress
    val game = progress.last?.let { Game.of(it.game) } ?: Game.REGINE
    val number = progress.next(game)
    val record = progress.record(game, number)
    val total = Game.entries.size * Tier.COUNT
    val done = Stats.done(progress)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Linea.margin)) {
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Label("PuzzleShelf", 20, weight = Extra)
            val streak = Stats.streak(progress.days, LocalDate.now())
            if (streak > 0) Label(if (streak == 1) "1 giorno di fila" else "$streak giorni di fila", 15, weight = Semi, color = Linea.muted)
        }
        val running = record.status == Status.IN_CORSO
        Percent(Format.percent(done, total))
        Label("${Format.count(done)} puzzle completati su ${Format.count(total)}", 15, color = Linea.muted)
        // quanto ha dato ogni gioco, con il suo colore
        Canvas(Modifier.padding(top = 10.dp).fillMaxWidth().height(8.dp)) {
            drawRect(Linea.track)
            var x = 0f
            for (g in Game.entries) {
                val width = size.width * Stats.of(progress, g).done / total
                drawRect(g.color, Offset(x, 0f), Size(width, size.height))
                x += width
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp).background(game.color).clickable(role = Role.Button) { onPlay(game, number) }.padding(horizontal = 16.dp, vertical = 14.dp),
            Arrangement.SpaceBetween, Alignment.CenterVertically,
        ) {
            Label("${game.title} $number", 22, Modifier.weight(1f), Extra, Linea.paper)
            Label(if (running) "Riprendi, ${Format.clock(record.ms)}" else "Gioca", 18, weight = Semi, color = Linea.paper)
        }
        Spacer(Modifier.height(12.dp))
        for (g in Game.entries) {
            val stats = Stats.of(progress, g)
            Column(Modifier.fillMaxWidth().height(60.dp).clickable(role = Role.Button) { onOpen(g) }, Arrangement.Center) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Label(g.title, 20, weight = Extra, color = g.color)
                    Label("${stats.done}", 20, weight = Semi)
                }
                Bar(stats.done / 1000f, Modifier.padding(top = 6.dp).height(4.dp), g.color)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** La cifra enorme: larga quanto lo schermo, qualunque sia la dimensione dei caratteri del telefono. */
@Composable
private fun Percent(text: String) = BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 10.dp)) {
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontFamily = Archivo, fontWeight = Extra, fontFeatureSettings = "tnum", color = Linea.ink)
    fun sized(size: TextUnit) = style.copy(fontSize = size, lineHeight = size, letterSpacing = size * -.05f)
    val density = LocalDensity.current
    val size = remember(text, maxWidth, density) {
        val trial = with(density) { 100.dp.toSp() }
        val width = with(density) { measurer.measure(text, sized(trial), softWrap = false, maxLines = 1).size.width.toDp() }
        with(density) { (100.dp * (maxWidth / width * .98f)).coerceAtMost(128.dp).toSp() }
    }
    Text(text, maxLines = 1, softWrap = false, style = sized(size))
}

@Composable
fun LevelsScreen(store: Store, game: Game, onBack: () -> Unit, onPlay: (Int) -> Unit) {
    val progress = store.progress
    val all = progress.of(game)
    val stats = remember(progress, game) { Stats.of(progress, game) }
    val next = progress.next(game)
    val focus = progress.last?.takeIf { it.game == game.key }?.number ?: next
    var tier by rememberSaveable(game) { mutableStateOf(Tier.of(focus)) }
    var help by rememberSaveable(game) { mutableStateOf(false) }
    if (help) return RulesScreen(game) { help = false }
    Column(Modifier.fillMaxSize().padding(horizontal = Linea.margin)) {
        TopBar(game.title, color = game.color, onHelp = { help = true }, onBack = onBack)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.spacedBy(12.dp)) {
            Figure(Format.count(stats.done), "completati", Modifier.weight(1f), game.color)
            Figure(Format.count(stats.inProgress), "in corso", Modifier.weight(1f))
            Figure(Format.count(stats.todo), "da fare", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
            for (t in Tier.entries) Box(
                Modifier.weight(1f).height(46.dp).topLine(t == tier, if (t == tier) game.color else Linea.faint).clickable(role = Role.Tab) { tier = t }, Alignment.Center,
            ) { Label(t.title, 16, Modifier.padding(top = 4.dp), Semi, if (t == tier) Linea.ink else Linea.muted) }
        }
        key(tier) {
            val numbers = remember { tier.numbers.toList() }
            // si apre sulla riga dell'ultimo puzzle giocato, con un paio di righe sopra
            val start = if (focus in tier.numbers) ((focus - tier.numbers.first) / 7 - 2).coerceAtLeast(0) * 7 else 0
            LazyVerticalGrid(
                GridCells.Fixed(7), Modifier.fillMaxWidth().weight(1f), rememberLazyGridState(start), PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(numbers, key = { it }) { n -> Level(n, game, all[n]?.status ?: Status.DA_FARE) { onPlay(n) } }
            }
        }
        MainButton(if (progress.record(game, next).status == Status.IN_CORSO) "Riprendi il $next" else "Gioca il $next", game.color, Modifier.padding(vertical = 14.dp)) { onPlay(next) }
    }
}

@Composable
private fun Level(number: Int, game: Game, status: Status, onClick: () -> Unit) {
    val (fill, text) = when (status) {
        Status.COMPLETATO -> game.color to Linea.paper
        Status.IN_CORSO -> game.tint to game.color
        Status.DA_FARE -> Linea.paper to Linea.ink
    }
    val words = when (status) { Status.COMPLETATO -> "completato"; Status.IN_CORSO -> "in corso"; Status.DA_FARE -> "da fare" }
    Box(
        Modifier.aspectRatio(1f).background(fill)
            .border(if (status == Status.IN_CORSO) 3.dp else 1.dp, when (status) { Status.COMPLETATO, Status.IN_CORSO -> game.color; Status.DA_FARE -> Linea.faint })
            .clickable(role = Role.Button, onClick = onClick),
        Alignment.Center,
    ) { Label("$number", 16, Modifier.clearAndSetSemantics { contentDescription = "Puzzle $number, $words" }, if (status == Status.IN_CORSO) Extra else Semi, text, maxLines = 1) }
}

@Composable
fun StatsScreen(store: Store) {
    val progress = store.progress
    val all = remember(progress) { Game.entries.map { Stats.of(progress, it) } }
    val most = all.maxOf { it.totalMs }.coerceAtLeast(1)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Linea.margin)) {
        Label("Statistiche", 24, Modifier.padding(top = 14.dp), Extra)
        val size = with(LocalDensity.current) { 68.dp.toSp() }
        Text(Format.duration(all.sumOf { it.totalMs }), maxLines = 1, softWrap = false, style = TextStyle(fontFamily = Archivo, fontWeight = Extra, fontSize = size, lineHeight = size * 1.05f, letterSpacing = size * -.02f, color = Linea.ink))
        Label("tempo totale di gioco", 15, color = Linea.muted)
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(10.dp)) {
            Figure(Format.count(all.sumOf { it.done }), "completati", Modifier.weight(1f), size = 24)
            Figure("${Stats.streak(progress.days, LocalDate.now())}", "giorni di fila", Modifier.weight(1f), size = 24)
            Figure("${Stats.longestStreak(progress.days)}", "serie migliore", Modifier.weight(1f), size = 24)
        }
        for (s in all) Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Label(s.game.title, 17, weight = Extra, color = s.game.color)
                Label(Format.duration(s.totalMs), 17, weight = Semi)
            }
            Bar(s.totalMs.toFloat() / most, Modifier.padding(vertical = 5.dp).height(10.dp), s.game.color, Color.Transparent)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Label("${Format.count(s.done)} completati", 14, color = Linea.muted)
                if (s.done > 0) Label("media ${Format.clock(s.averageMs)}" + if (s.bestMs > 0) ", record ${Format.clock(s.bestMs)}" else "", 14, color = Linea.muted)
            }
        }
        Label("La media conta la prima volta che completi un puzzle, il record solo le partite senza aiuti.", 14, Modifier.padding(vertical = 20.dp), color = Linea.muted)
    }
}
