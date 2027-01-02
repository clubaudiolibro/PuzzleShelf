# PuzzleShelf

App Android personale con sei rompicapo da pochi minuti: Regine, Sole e Luna, Percorso, Mini Sudoku, Rettangoli e Ponti.
Ogni gioco ha 1.000 puzzle, dal più facile al più difficile, tutti aperti da subito, un suo colore e una pagina «Come si gioca». Funziona senza internet;
i dati escono dal telefono solo se accendi il backup su Google Drive.

## Installare e aggiornare con Obtainium

1. In Obtainium tocca **Aggiungi app** e incolla `https://github.com/clubaudiolibro/PuzzleShelf`.
2. Tocca **Aggiungi**, poi **Installa**.
3. Le versioni nuove si installano sopra la vecchia: i progressi restano.
   **Non disinstallare** l'app per aggiornarla, altrimenti si cancellano.

## Backup su Google Drive

Nell'app: scheda **Backup**, interruttore **Copia settimanale su Drive**. Una copia a settimana con il Wi-Fi; restano le ultime 4.
Serve un client OAuth di tipo Android nel progetto Google Cloud di FilmShelf:
pacchetto `it.clubaudiolibro.puzzleshelf`, SHA-1 `9B:25:E4:F7:94:D5:EC:95:1C:E2:4E:A6:E6:82:82:E0:FB:DA:7B:62`.

## Pubblicare una versione nuova

Si cambia `versione.txt`: nella prima riga il numero, sotto le novità. Quando arriva su `main`, la Action **Release** pubblica l'APK firmato.
La chiave di firma sta nei secret `SIGNING_KEYSTORE` e `SIGNING_PASSWORD` e deve restare sempre la stessa.

## Come è fatta

- `core/`: regole dei giochi, aiuti, progressi, statistiche, formato del backup. Non dipende da Android.
- `app/`: schermate (Jetpack Compose), salvataggio, Drive. Colori e caratteri: `app/src/main/java/it/clubaudiolibro/puzzleshelf/ui/Linea.kt`.
- `app/src/main/assets/puzzle/`: i puzzle, uno per riga. **L'ordine non va mai cambiato**: i progressi salvati si riferiscono al numero di riga.
- `app/src/main/assets/galleria/`: le immagini della galleria (originali vettoriali in `strumenti/galleria/`). Gli achievement stanno in `core/.../Gallery.kt`; **le loro chiavi non vanno mai cambiate**: sono nei dati salvati.
- `strumenti/genera.cpp`: il programma che li ha generati, scartando i doppioni e le soluzioni non uniche.
- `strumenti/verifica.py`: il controllo indipendente (OR-Tools): ogni puzzle ha una e una sola soluzione.

A ogni modifica la Action **Compila e verifica** esegue i test e prova l'APK su un telefono simulato.

## Licenze

Carattere [Archivo](docs/LICENSE-Archivo-OFL.txt), SIL Open Font License.
Il file `DriveBackup.kt` deriva da quello di FilmShelf (GPL-3.0-or-later).
