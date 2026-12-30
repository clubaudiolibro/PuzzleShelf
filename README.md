# PuzzleShelf

App Android personale con sei rompicapo da pochi minuti: Regine, Sole e Luna, Percorso, Mini Sudoku, Rettangoli e Ponti.
Ogni gioco ha 1.000 puzzle, dal più facile al più difficile, tutti aperti da subito. Funziona senza internet;
i dati escono dal telefono solo se accendi il backup su Google Drive.

## Come è fatta

- `core/`: regole dei giochi, aiuti, progressi, statistiche, formato del backup. Non dipende da Android.
- `app/`: schermate (Jetpack Compose), salvataggio, Drive. Colori e caratteri: `app/src/main/java/it/clubaudiolibro/puzzleshelf/ui/Linea.kt`.
- `app/src/main/assets/puzzle/`: i puzzle, uno per riga. **L'ordine non va mai cambiato**: i progressi salvati si riferiscono al numero di riga.
- `strumenti/genera.cpp`: il programma che li ha generati, scartando i doppioni e le soluzioni non uniche.
- `strumenti/verifica.py`: il controllo indipendente (OR-Tools): ogni puzzle ha una e una sola soluzione.

A ogni modifica la Action **Compila e verifica** esegue i test e prova l'APK su un telefono simulato.

## Licenze

Carattere [Archivo](docs/LICENSE-Archivo-OFL.txt), SIL Open Font License.
Il file `DriveBackup.kt` deriva da quello di FilmShelf (GPL-3.0-or-later).
