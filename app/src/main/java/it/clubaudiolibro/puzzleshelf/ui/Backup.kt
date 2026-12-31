package it.clubaudiolibro.puzzleshelf.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import it.clubaudiolibro.puzzleshelf.BuildConfig
import it.clubaudiolibro.puzzleshelf.core.*
import it.clubaudiolibro.puzzleshelf.data.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Tutto quello che si può fare con le copie dei dati, come in MyBorsello. */
class BackupActions(private val context: Context, private val store: Store, private val drive: DriveBackup, private val scope: CoroutineScope) {
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var enabled by mutableStateOf(drive.enabled)
        private set
    var last by mutableStateOf(drive.lastBackupMillis)
        private set
    var overdue by mutableStateOf(drive.overdueNotice())
        private set
    var hasSafetyCopy by mutableStateOf(store.safetyCopy.exists())
        private set

    /** Copie su Drive tra cui scegliere. */
    var copies by mutableStateOf<List<DriveCopy>?>(null)

    /** Il contenuto scelto, in attesa di conferma. */
    var pending by mutableStateOf<String?>(null)

    internal var launchConsent: (IntentSenderRequest) -> Unit = {}
    internal var launchOpen: () -> Unit = {}
    internal var launchSave: (String) -> Unit = {}
    private var afterConsent: (suspend (String) -> Unit)? = null

    private fun work(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            message = null
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                message = e.message
            } catch (e: Exception) {
                message = "Non riuscito (${e.message ?: e.javaClass.simpleName})"
            } finally {
                busy = false
                enabled = drive.enabled
                last = drive.lastBackupMillis
                overdue = drive.overdueNotice()
                hasSafetyCopy = store.safetyCopy.exists()
            }
        }
    }

    /** Chiede a Google il permesso, se serve con la sua schermata, poi esegue [then]. */
    private suspend fun withDrive(answer: DriveAuthorization? = null, then: suspend (String) -> Unit) {
        when (val a = answer ?: drive.authorize()) {
            is DriveAuthorization.Granted -> then(a.token)
            is DriveAuthorization.Failed -> message = "Collegamento a Google Drive non riuscito. ${a.reason}"
            is DriveAuthorization.NeedsConsent -> {
                afterConsent = then
                launchConsent(IntentSenderRequest.Builder(a.intent.intentSender).build())
            }
        }
    }

    internal fun consentResult(data: Intent?) {
        val then = afterConsent ?: return
        afterConsent = null
        work { withDrive(drive.consentResult(data), then) }
    }

    private fun report(problem: String?) {
        message = problem?.let { "Backup non riuscito. $it" } ?: "Backup fatto su Google Drive."
    }

    fun switchDrive(on: Boolean) = work { if (on) withDrive { report(drive.connect(it)) } else drive.disconnect() }
    fun backUpNow() = work { report(drive.backUpNow()) }

    fun restoreFromDrive() = work {
        withDrive { token ->
            val found = drive.copies(token)
            copies = found.ifEmpty { null }
            if (found.isEmpty()) message = "Su Drive non ci sono copie."
        }
    }

    fun pick(copy: DriveCopy) {
        copies = null
        work { withDrive { token -> prepare(drive.download(token, copy.id)) } }
    }

    fun restoreFromFile() = launchOpen()
    fun restoreSafetyCopy() = work { prepare(withContext(Dispatchers.IO) { store.safetyCopy.readText() }) }

    /** Controlla il file prima di chiedere conferma. */
    private fun prepare(text: String) {
        Backup.decode(text)
        pending = text
    }

    internal fun opened(uri: Uri?) {
        if (uri != null) work {
            prepare(withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } })
        }
    }

    fun confirm() {
        val text = pending ?: return
        pending = null
        work {
            store.restore(text)
            message = "Dati ripristinati."
        }
    }

    fun saveToFile() = launchSave("puzzleshelf-${LocalDate.now()}.json")

    internal fun saveTo(uri: Uri?) {
        if (uri != null) work {
            val text = Backup.encode(store.progress, System.currentTimeMillis())
            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.encodeToByteArray()) } }
            message = "File salvato."
        }
    }
}

@Composable
fun BackupScreen(store: Store) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val actions = remember { BackupActions(context.applicationContext, store, DriveBackup(context), scope) }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { actions.consentResult(it.data) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { actions.opened(it) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { actions.saveTo(it) }
    actions.launchConsent = consent::launch
    actions.launchOpen = { open.launch(arrayOf("*/*")) }
    actions.launchSave = save::launch

    val idle = !actions.busy
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Linea.margin), Arrangement.spacedBy(12.dp)) {
        Label("Backup", 24, Modifier.padding(top = 14.dp), Extra)
        val notice = if (actions.busy) "Un momento…" else actions.message ?: actions.overdue
        if (notice != null) Label(notice, 16, Modifier.fillMaxWidth().border(2.dp, Linea.accent).padding(14.dp), Semi)

        Toggle(
            "Copia settimanale su Drive", "Una volta a settimana, con il Wi-Fi. Restano le ultime 4 copie, non cifrate, nella cartella PuzzleShelf backup.",
            actions.enabled, idle, actions::switchDrive,
        )
        if (actions.last > 0) Label("Ultima copia: ${Format.date(Instant.ofEpochMilli(actions.last).atZone(ZoneId.systemDefault()).toLocalDate())}", 15, color = Linea.muted)
        if (actions.enabled) PlainButton("Fai una copia ora", enabled = idle, onClick = actions::backUpNow)
        PlainButton("Ripristina da Drive", enabled = idle, onClick = actions::restoreFromDrive)

        Label("File sul telefono", 20, Modifier.padding(top = 14.dp), Extra)
        PlainButton("Salva una copia", enabled = idle, onClick = actions::saveToFile)
        PlainButton("Ripristina da un file", enabled = idle, onClick = actions::restoreFromFile)
        if (actions.hasSafetyCopy) PlainButton("Torna ai dati di prima del ripristino", enabled = idle, onClick = actions::restoreSafetyCopy)

        Label("Partita", 20, Modifier.padding(top = 14.dp), Extra)
        Toggle("Segnala gli errori", "Le caselle che violano una regola diventano nere mentre giochi.", store.progress.showErrors, true) { on -> store.update { it.copy(showErrors = on) } }
        Label("Versione ${BuildConfig.VERSION_NAME}", 14, Modifier.padding(vertical = 16.dp), color = Linea.muted)
    }

    actions.copies?.let { list ->
        Sheet("Quale copia?", { actions.copies = null }) {
            for (copy in list) {
                val day = copy.name.removePrefix("puzzleshelf-backup-").removeSuffix(".json")
                PlainButton(runCatching { "Copia del ${Format.date(LocalDate.parse(day))}" }.getOrDefault(copy.name)) { actions.pick(copy) }
            }
        }
    }
    if (actions.pending != null) Sheet("Ripristinare?", { actions.pending = null }) {
        Label("Tutti i progressi di adesso vengono sostituiti con quelli della copia. Prima li metto al sicuro sul telefono.", 16, color = Linea.muted, line = 22)
        MainButton("Ripristina", onClick = actions::confirm)
    }
}

@Composable
private fun Toggle(title: String, text: String, on: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().toggleable(value = on, enabled = enabled, role = Role.Switch, onValueChange = onChange), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Label(title, 18, weight = Semi)
            Label(text, 15, color = Linea.muted, line = 20)
        }
        Switch(on, null, enabled = enabled, colors = SwitchDefaults.colors(checkedTrackColor = Linea.accent, uncheckedTrackColor = Linea.paper, uncheckedThumbColor = Linea.muted, uncheckedBorderColor = Linea.muted))
    }

@Composable
private fun Sheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Dialog(onClose) {
    Column(Modifier.fillMaxWidth().background(Linea.paper).border(3.dp, Linea.ink).padding(20.dp), Arrangement.spacedBy(12.dp)) {
        Label(title, 22, weight = Extra)
        content()
        PlainButton("Annulla", onClick = onClose)
    }
}
