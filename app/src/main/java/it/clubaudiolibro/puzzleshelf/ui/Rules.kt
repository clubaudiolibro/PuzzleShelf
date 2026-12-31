package it.clubaudiolibro.puzzleshelf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.puzzleshelf.core.Game

/** "Come si gioca": un esempio risolto, le regole e i gesti. */
@Composable
fun RulesScreen(game: Game, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().padding(horizontal = Linea.margin)) {
        TopBar("Come si gioca", color = game.color, onBack = onClose)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Label(game.title, 20, Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp), Extra)
            val puzzle = game.example
            GameBoard(puzzle, puzzle.solved, emptySet(), enabled = false, selected = null, onSelect = {}, onChange = {}, modifier = Modifier.width(210.dp))
            Label("Un esempio già risolto", 14, Modifier.padding(top = 8.dp), color = Linea.muted)
            Points("Regole", game.rules, game)
            Points("Come si fa", game.moves, game)
            Spacer(Modifier.height(16.dp))
        }
        MainButton("Ho capito", game.color, Modifier.padding(vertical = 14.dp), onClose)
    }
}

@Composable
private fun Points(title: String, lines: List<String>, game: Game) = Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
    Label(title, 18, weight = Extra)
    for (line in lines) Row(Modifier.padding(top = 8.dp)) {
        Box(Modifier.padding(top = 7.dp, end = 10.dp).size(8.dp).background(game.color))
        Label(line, 16, line = 22)
    }
}
