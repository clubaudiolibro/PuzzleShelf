package it.clubaudiolibro.puzzleshelf

import android.app.Application
import it.clubaudiolibro.puzzleshelf.data.DriveBackup

class PuzzleShelfApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // l'unico lavoro in background: il controllo giornaliero del backup, solo se è acceso
        if (DriveBackup(this).enabled) DriveBackup.schedule(this)
    }
}
