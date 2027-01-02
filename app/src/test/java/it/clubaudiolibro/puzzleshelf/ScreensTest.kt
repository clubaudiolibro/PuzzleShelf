package it.clubaudiolibro.puzzleshelf

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import it.clubaudiolibro.puzzleshelf.core.*
import it.clubaudiolibro.puzzleshelf.data.Store
import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** L'app vera su uno schermo simulato; le immagini restano in app/build/schermate. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "it-rIT-w412dp-h900dp-xhdpi")
class ScreensTest {
    private val today = LocalDate.now()
    private lateinit var store: Store

    /** Dati inventati: qualche centinaio di puzzle fatti e una partita a metà per ogni gioco. */
    private fun sample(): Progress {
        val done = listOf(317, 204, 452, 128, 86, 41)
        val seconds = listOf(190, 160, 110, 210, 140, 245)
        var p = Progress(days = (0L until 12).map { today.toEpochDay() - it }.toSet() + (20L until 43).map { today.toEpochDay() - it })
        val records = Game.entries.mapIndexed { g, game ->
            val finished = (1..done[g]).associateWith { n -> (seconds[g] * 1000L * (50 + n * 37 % 100) / 100).let { Record(totalMs = it, firstMs = it, bestMs = it, done = true) } }
            val puzzle = store.puzzle(game, done[g] + 1)
            game.key to finished + (done[g] + 1 to Record(state = half(puzzle), ms = 134_000, totalMs = 134_000)) + (done[g] + 5 to Record(state = half(store.puzzle(game, done[g] + 5)), ms = 9_000, totalMs = 9_000))
        }.toMap()
        p = p.copy(records = records)
        return p
    }

    private fun half(p: Puzzle): List<Int> {
        var s = p.initial
        repeat(200) { val (a, b) = p.progress(s); if (a * 100 < b * 55) p.hint(s)?.let { s = it.state } }
        return s
    }

    @get:Rule(order = 0)
    val data = object : ExternalResource() {
        override fun before() {
            val app = RuntimeEnvironment.getApplication()
            store = Store(app)
            store.tick { sample() }
            Store.use(store)
        }
        override fun after() = Store.use(null)
    }

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        rule.waitForIdle()
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File("build/schermate").apply { mkdirs() }.resolve("$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun tap(text: String, substring: Boolean = false) = rule.onAllNodesWithText(text, substring).onLast().performClick()
    private fun board(title: String) = rule.onNodeWithContentDescription("Tavola di $title")
    private fun TouchInjectionScope.at(cell: Int, n: Int) = Offset((cell % n + .5f) * width / n, (cell / n + .5f) * height / n)
    private fun back() = rule.onNodeWithContentDescription("Indietro").performClick()

    @Test
    fun schede() {
        shot("1-giochi")
        tap("Regine")
        shot("2-griglia")
        rule.onNodeWithContentDescription("Puzzle 318, in corso").assertExists()
        rule.onNodeWithContentDescription("Puzzle 317, completato").assertExists()
        tap("Difficile")
        rule.onNodeWithContentDescription("Puzzle 701, da fare").assertExists()
        back()
        tap("Statistiche")
        shot("3-statistiche")
        tap("Backup")
        shot("4-backup")
    }

    @Test
    fun ogniGiocoSiVede() {
        for (g in Game.entries) {
            rule.onNodeWithText(g.title, useUnmergedTree = false).let { }
            rule.onAllNodesWithText(g.title).onLast().performScrollTo().performClick()
            rule.onNodeWithText("Riprendi il", substring = true).performClick()
            shot("5-${g.key}")
            // le istruzioni si aprono e si chiudono senza perdere la partita
            rule.onNodeWithContentDescription("Come si gioca").performClick()
            rule.onNodeWithText(g.rules[0]).assertExists()
            shot("9-regole-${g.key}")
            tap("Ho capito")
            board(g.title).assertExists()
            back()
            back()
        }
    }

    private fun openPuzzle(game: Game, number: Int) {
        rule.onAllNodesWithText(game.title).onLast().performScrollTo().performClick()
        rule.onNodeWithContentDescription("Puzzle $number, da fare").performClick()
    }

    @Test
    fun regineSiRisolveToccando() {
        val number = 320
        val p = store.puzzle(Game.REGINE, number) as Regine
        openPuzzle(Game.REGINE, number)
        // due regine in conflitto restano come le altre
        for (c in 0..1) repeat(2) { board("Regine").performTouchInput { click(at(c, p.n)) } }
        assertEquals(setOf(0, 1), p.errors(store.progress.record(Game.REGINE, number).state))
        shot("6-regine-errore")
        tap("Annulla")
        tap("Da capo")
        assertEquals(Status.DA_FARE, store.progress.record(Game.REGINE, number).status)
        // trascinando si escludono le caselle, poi si tolgono
        board("Regine").performTouchInput { swipe(at(0, p.n), at(p.n - 1, p.n), 300) }
        assertEquals(p.n, store.progress.record(Game.REGINE, number).state.count { it == Regine.EXCLUDED })
        tap("Annulla")
        // con l'interruttore acceso, su una casella esclusa dalla regina basta un tocco per la corona
        repeat(2) { board("Regine").performTouchInput { click(at(0, p.n)) } }
        tap("Escludi in automatico")
        assertEquals(true, store.progress.autoExclude)
        shot("6-regine-automatico")
        board("Regine").performTouchInput { click(at(1, p.n)) }
        assertEquals(Regine.QUEEN, store.progress.record(Game.REGINE, number).state[1])
        tap("Escludi in automatico")
        tap("Da capo")
        for (c in p.solved.indices.filter { p.solved[it] == Regine.QUEEN }) repeat(2) { board("Regine").performTouchInput { click(at(c, p.n)) } }
        rule.onNodeWithText("Completato").assertExists()
        assertEquals(Status.COMPLETATO, store.progress.record(Game.REGINE, number).status)
        shot("7-completato")
        // da un puzzle finito si torna dritti alla home
        tap("Home")
        rule.onNodeWithText("puzzle completati su", substring = true).assertExists()
        rule.onAllNodesWithText("Riprendi", substring = true).assertCountEquals(0)
        rule.onAllNodesWithText("Regine").onLast().performClick()
        rule.onNodeWithContentDescription("Puzzle $number, completato").performClick()
        tap("Rigioca")
        assertEquals(p.initial, store.progress.record(Game.REGINE, number).state)
        assertEquals(Status.COMPLETATO, store.progress.record(Game.REGINE, number).status)
    }

    @Test
    fun soleLunaPercorsoSudoku() {
        val a = store.puzzle(Game.SOLE_LUNA, 206) as SoleLuna
        openPuzzle(Game.SOLE_LUNA, 206)
        for (c in a.solved.indices) if (!a.isGiven(c)) repeat(a.solved[c]) { board("Sole e Luna").performTouchInput { click(at(c, a.n)) } }
        rule.onNodeWithText("Completato").assertExists()
        back(); back()

        val b = store.puzzle(Game.PERCORSO, 454) as Percorso
        openPuzzle(Game.PERCORSO, 454)
        shot("8-percorso-inizio")
        fun line() = store.progress.record(Game.PERCORSO, 454).state
        val second = b.solved.indexOfFirst { b.numbers[it] == 2 }
        val part = b.solved.subList(0, second + 3)
        // andata e ritorno sulle stesse caselle: la linea resta
        board("Percorso").performTouchInput {
            down(at(part[0], b.n))
            for (c in part + part.reversed()) moveTo(at(c, b.n))
            up()
        }
        assertEquals(part, line())
        shot("8-percorso")
        // un tocco sulla linea, anche dove non c'è un numero, la cancella fino a lì
        board("Percorso").performTouchInput { click(at(part[second + 1], b.n)) }
        assertEquals(part.dropLast(1), line())
        // e trascinando da un punto più indietro si riparte da quello
        board("Percorso").performTouchInput {
            down(at(part[1], b.n))
            for (c in part.drop(1)) moveTo(at(c, b.n))
            up()
        }
        assertEquals(part, line())
        board("Percorso").performTouchInput {
            down(at(b.solved[0], b.n))
            for (c in b.solved) moveTo(at(c, b.n))
            up()
        }
        rule.onNodeWithText("Completato").assertExists()
        back(); back()

        val c = store.puzzle(Game.SUDOKU, 130) as Sudoku
        openPuzzle(Game.SUDOKU, 130)
        val empty = (0 until 36).filter { !c.isGiven(it) }
        board("Mini Sudoku").performTouchInput { click(at(empty[0], 6)) }
        tap("Note")
        tap("1"); tap("4")
        shot("8-note")
        tap("Note attive")
        for (i in empty) {
            board("Mini Sudoku").performTouchInput { click(at(i, 6)) }
            tap("${c.solved[i]}")
        }
        rule.onNodeWithText("Completato").assertExists()
    }

    @Test
    fun rettangoliPonti() {
        val a = store.puzzle(Game.RETTANGOLI, 88) as Rettangoli
        openPuzzle(Game.RETTANGOLI, 88)
        // un rettangolo che ne incontra un altro si ferma prima
        fun drawn() = a.rects(store.progress.record(Game.RETTANGOLI, 88).state)
        board("Rettangoli").performTouchInput { swipe(at(2 * a.n, a.n), at(3 * a.n + 1, a.n), 200) }
        board("Rettangoli").performTouchInput { swipe(at(0, a.n), at(2 * a.n + 1, a.n), 200) }
        assertEquals(listOf(Rect(2, 0, 2, 2), Rect(0, 0, 2, 2)), drawn())
        tap("Da capo")
        for (r in a.rects(a.solved)) board("Rettangoli").performTouchInput {
            swipe(at(r.row * a.n + r.column, a.n), at((r.row + r.height - 1) * a.n + r.column + r.width - 1, a.n), 200)
        }
        rule.onNodeWithText("Completato").assertExists()
        back(); back()

        val b = store.puzzle(Game.PONTI, 43) as Ponti
        openPuzzle(Game.PONTI, 43)
        b.links.forEachIndexed { i, l ->
            val (p, q) = b.islands[l.a] to b.islands[l.b]
            // una volta trascinando, l'altra toccando in mezzo
            if (b.solved[i] >= 1) board("Ponti").performTouchInput { swipe(at(p.row * b.n + p.column, b.n), at(q.row * b.n + q.column, b.n), 200) }
            if (b.solved[i] == 2) board("Ponti").performTouchInput { click((at(p.row * b.n + p.column, b.n) + at(q.row * b.n + q.column, b.n)) / 2f) }
        }
        rule.onNodeWithText("Completato").assertExists()
    }

    @Test
    fun galleria() {
        // dai progressi già fatti si parte con dei pezzi da mettere
        val won = Gallery(store.progress, today).waiting.filter { it in Picture.ARCIPELAGO.achievements }
        assertEquals(8, won.size)
        tap("Galleria")
        shot("10-galleria-da-mettere")
        rule.onNodeWithText("Metti gli 8 pezzi").performClick()
        rule.waitForIdle()
        assertEquals(won.map { it.key }.toSet(), store.progress.placed)
        shot("10-galleria-arcipelago")
        tap("Castello")
        tap("Metti i", substring = true)
        // toccando un pezzo che manca si legge come ottenerlo
        val missing = Picture.CASTELLO.achievements.first { it.key == "50-ponti" }
        val cell = Picture.CASTELLO.cell(Picture.CASTELLO.achievements.indexOf(missing))
        rule.onNodeWithContentDescription("Castello, ", substring = true).performTouchInput { click(at(cell, 4)) }
        shot("10-galleria-castello")
        rule.onAllNodesWithText(missing.text).assertCountEquals(2)
        tap("Città")
        shot("10-galleria-citta")
        // completa: l'immagine intera, senza i tagli
        rule.runOnUiThread { store.tick { it.copy(allGamesInADay = true, placed = Picture.all.map { a -> a.key }.toSet()) } }
        tap("Arcipelago")
        rule.onNodeWithText("Immagine completata!").assertExists()
        shot("10-galleria-completa")
    }

    @Test
    fun aFinePuzzleCompareIlPezzo() {
        rule.runOnUiThread { store.tick { Progress() } }
        val p = store.puzzle(Game.SUDOKU, 1) as Sudoku
        rule.onAllNodesWithText("Mini Sudoku").onLast().performScrollTo().performClick()
        tap("Gioca il 1")
        for (i in (0 until 36).filter { !p.isGiven(it) }) {
            board("Mini Sudoku").performTouchInput { click(at(i, 6)) }
            tap("${p.solved[i]}")
        }
        shot("11-nuovo-pezzo")
        tap("Nuovo pezzo!")
        tap("Metti il pezzo")
        assertEquals(setOf("primo-sudoku"), store.progress.placed)
        back()
        rule.onNodeWithText("Completato").assertExists()
        rule.onAllNodesWithText("Nuovo pezzo!").assertCountEquals(0)
    }

    @Test
    fun ripristinoEFile() {
        val before = store.progress
        val copy = Backup.encode(Progress(autoExclude = true), 1)
        kotlinx.coroutines.runBlocking { store.restore(copy) }
        assertEquals(Progress(autoExclude = true), store.progress)
        assertEquals(before, Backup.decode(store.safetyCopy.readText()))
        // riaperta, l'app rilegge dal file quello che aveva
        assertEquals(store.progress, Store(RuntimeEnvironment.getApplication()).progress)
    }
}
