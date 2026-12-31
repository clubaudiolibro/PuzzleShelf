package it.clubaudiolibro.puzzleshelf.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupFile(val app: String, val formatVersion: Int, val createdAt: Long, val data: Progress)

class BackupException(message: String) : Exception(message)

object Backup {
    const val FORMAT_VERSION = 1
    private const val APP = "PuzzleShelf"
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(data: Progress, createdAt: Long): String =
        json.encodeToString(BackupFile.serializer(), BackupFile(APP, FORMAT_VERSION, createdAt, data))

    /** Controlla la copia per intero prima che i dati attuali vengano toccati. */
    fun decode(text: String): Progress {
        val file = try {
            json.decodeFromString(BackupFile.serializer(), text.removePrefix("\uFEFF"))
        } catch (_: Exception) {
            throw BackupException("Il file non è un backup di PuzzleShelf o è rovinato")
        }
        if (file.app != APP) throw BackupException("Il file non è un backup di PuzzleShelf")
        if (file.formatVersion > FORMAT_VERSION) throw BackupException("Il backup viene da una versione più nuova: aggiorna l'app")
        val ok = file.data.records.all { (key, all) ->
            Game.of(key) != null && all.all { (number, r) -> number in 1..Tier.COUNT && listOf(r.ms, r.totalMs, r.firstMs, r.bestMs).all { it >= 0 } }
        } && file.data.last.let { it == null || (Game.of(it.game) != null && it.number in 1..Tier.COUNT) }
        if (!ok) throw BackupException("Il backup è incompleto o rovinato")
        return file.data
    }
}
