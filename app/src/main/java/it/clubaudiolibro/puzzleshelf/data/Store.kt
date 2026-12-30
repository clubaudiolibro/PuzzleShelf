package it.clubaudiolibro.puzzleshelf.data

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import it.clubaudiolibro.puzzleshelf.core.Backup
import it.clubaudiolibro.puzzleshelf.core.BackupException
import it.clubaudiolibro.puzzleshelf.core.Game
import it.clubaudiolibro.puzzleshelf.core.Progress
import it.clubaudiolibro.puzzleshelf.core.Puzzle
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * I progressi, in memoria e in un solo file sul telefono, nello stesso formato del backup.
 * Si modifica solo dal thread principale; la scrittura avviene in disparte.
 */
class Store(context: Context) {
    private val app = context.applicationContext
    private val file = AtomicFile(File(app.filesDir, "progressi.json"))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lines = mutableMapOf<Game, List<String>>()

    var progress by mutableStateOf(read())
        private set

    /** La copia dei dati di prima dell'ultimo ripristino. */
    val safetyCopy = File(app.filesDir, "prima-del-ripristino.json")

    private fun read(): Progress = try {
        Backup.decode(file.readFully().decodeToString())
    } catch (_: IOException) {
        Progress()
    } catch (_: BackupException) {
        // un file illeggibile non si butta: resta da parte
        runCatching { file.baseFile.copyTo(File(app.filesDir, "progressi-illeggibili.json"), overwrite = true) }
        Progress()
    }

    /** Il tempo che passa resta in memoria: al file ci pensano le mosse e l'uscita dall'app. */
    fun tick(change: (Progress) -> Progress) {
        progress = change(progress)
    }

    private var scheduled = false

    fun update(change: (Progress) -> Progress) {
        progress = change(progress)
        if (scheduled) return
        scheduled = true
        scope.launch {
            delay(3000)
            withContext(Dispatchers.Main) { scheduled = false }
            write()
        }
    }

    fun save() {
        scope.launch { write() }
    }

    @Synchronized
    private fun write() {
        val out = file.startWrite()
        try {
            out.write(Backup.encode(progress, System.currentTimeMillis()).encodeToByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
        }
    }

    /** Controlla il file, mette al sicuro i dati attuali, poi li sostituisce. */
    suspend fun restore(text: String) {
        val incoming = Backup.decode(text)
        val current = Backup.encode(progress, System.currentTimeMillis())
        withContext(Dispatchers.IO) { safetyCopy.writeText(current) }
        progress = incoming
        withContext(Dispatchers.IO) { write() }
    }

    fun puzzle(game: Game, number: Int): Puzzle {
        val all = lines.getOrPut(game) {
            app.assets.open("puzzle/${game.key}.jsonl").bufferedReader().useLines { l -> l.filter { it.isNotBlank() }.toList() }
        }
        return Puzzle.parse(game, all[number - 1])
    }

    companion object {
        @Volatile private var instance: Store? = null
        fun get(context: Context): Store = instance ?: synchronized(this) { instance ?: Store(context).also { instance = it } }

        /** Solo per i test. */
        fun use(store: Store?) { instance = store }
    }
}
