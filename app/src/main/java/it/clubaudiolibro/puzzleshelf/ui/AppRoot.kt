package it.clubaudiolibro.puzzleshelf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.puzzleshelf.core.Game
import it.clubaudiolibro.puzzleshelf.data.Store

private const val GIOCHI = "Giochi"
private const val STATISTICHE = "Statistiche"
private const val BACKUP = "Backup"

/** Le pagine aperte una sull'altra: una scheda, "griglia/regine", "partita/regine/318". */
@Composable
fun AppRoot(store: Store) {
    var stack by rememberSaveable(stateSaver = listSaver<List<String>, String>({ it }, { it })) { mutableStateOf(listOf(GIOCHI)) }
    fun open(page: String) { if (stack.last() != page) stack = stack + page }
    fun back() { if (stack.size > 1) stack = stack.dropLast(1) else if (stack[0] != GIOCHI) stack = listOf(GIOCHI) }
    BackHandler(stack != listOf(GIOCHI)) { back() }

    val page = stack.last().split("/")
    Column(Modifier.fillMaxSize().background(Linea.paper).safeDrawingPadding()) {
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                when (page[0]) {
                    "partita" -> Game.of(page[1])!!.let { game ->
                        PlayScreen(store, game, page[2].toInt(), ::back) { next -> stack = stack.dropLast(1) + "partita/${game.key}/$next" }
                    }
                    "griglia" -> Game.of(page[1])!!.let { game -> LevelsScreen(store, game, ::back) { open("partita/${game.key}/$it") } }
                    STATISTICHE -> StatsScreen(store)
                    BACKUP -> BackupScreen(store)
                    else -> HomeScreen(store, { open("griglia/${it.key}") }, { game, n -> open("partita/${game.key}/$n") })
                }
            }
        }
        if (stack.size == 1) Row(Modifier.padding(horizontal = Linea.margin).height(62.dp)) {
            for (tab in listOf(GIOCHI, STATISTICHE, BACKUP)) {
                val on = tab == stack[0]
                Box(Modifier.weight(1f).fillMaxHeight().topLine(on).selectable(on, role = Role.Tab) { stack = listOf(tab) }, Alignment.Center) {
                    Label(tab, 16, weight = if (on) Extra else Semi, color = if (on) Linea.ink else Linea.muted)
                }
            }
        }
    }
}
