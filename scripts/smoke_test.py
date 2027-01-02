#!/usr/bin/env python3
"""Prova l'APK release (con R8) su un emulatore: apre l'app, usa le schermate, controlla che non si chiuda."""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = "it.clubaudiolibro.puzzleshelf"


def adb(*args):
    return subprocess.run(["adb", *args], check=True, capture_output=True, text=True, errors="replace").stdout


def nodes():
    for _ in range(5):
        try:
            # se lo schermo non sta mai fermo il dump non scrive il file: meglio un errore che uno vecchio
            adb("shell", "rm", "-f", "/sdcard/ui.xml")
            adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
            return list(ET.fromstring(adb("shell", "cat", "/sdcard/ui.xml")).iter("node"))
        except (subprocess.CalledProcessError, ET.ParseError):
            time.sleep(2)
    raise SystemExit("impossibile leggere lo schermo")


def find(label, timeout=40):
    end = time.time() + timeout
    while time.time() < end:
        for n in nodes():
            if label in (n.get("text"), n.get("content-desc")):
                x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
                return (x1 + x2) // 2, (y1 + y2) // 2
        time.sleep(1)
    seen = [n.get("text") or n.get("content-desc") for n in nodes()]
    raise SystemExit(f"non trovo «{label}». Sullo schermo: {[s for s in seen if s]}")


def tap(label):
    x, y = find(label)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1)


def present(label):
    return any(label in (n.get("text"), n.get("content-desc")) for n in nodes())


def tap_last(label):
    """L'ultima voce con questo nome, scorrendo la lista se serve."""
    for _ in range(4):
        found = [n for n in nodes() if n.get("text") == label]
        if found:
            break
        # sugli schermi piccoli la lista continua sotto
        adb("shell", "input", "swipe", "160", "400", "160", "200", "300")
        time.sleep(1)
    else:
        find(label)
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", found[-1].get("bounds")))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(1)


def check_still(where):
    """A schermo fermo l'app non deve ridisegnare di continuo (batteria)."""
    time.sleep(2)
    adb("shell", "dumpsys", "gfxinfo", PKG, "reset")
    time.sleep(3)
    report = adb("shell", "dumpsys", "gfxinfo", PKG)
    frames = int(re.search(r"Total frames rendered: (\d+)", report).group(1))
    if frames > 60:
        raise SystemExit(f"{where}: lo schermo si ridisegna di continuo ({frames} fotogrammi in 3 secondi)")


def check_screenshot():
    """Gli screenshot devono mostrare l'app: se fossero bloccati il centro dello schermo sarebbe di un solo colore."""
    raw = subprocess.run(["adb", "exec-out", "screencap"], check=True, capture_output=True).stdout
    width, height = (int.from_bytes(raw[i:i + 4], "little") for i in (0, 4))
    pixels = raw[len(raw) - width * height * 4:]
    middle = pixels[width * (height // 4) * 4:width * (height * 3 // 4) * 4]
    colors = {middle[i:i + 4] for i in range(0, len(middle), 4)}
    if len(colors) < 2:
        raise SystemExit("lo screenshot non mostra il contenuto dell'app")


def main():
    adb("install", "-r", sys.argv[1])
    adb("logcat", "-c")
    adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity")

    # prima apertura: Regine 1; una mossa e il puzzle risulta in corso
    tap_last("Regine")
    tap("Gioca il 1")
    find("Regine 1")
    x, y = find("Tavola di Regine")
    adb("shell", "input", "tap", str(x), str(y))
    tap("Aiuto")
    find("1 / 7")
    check_screenshot()
    check_still("partita di Regine")
    # chiusa e riaperta: la partita c'è ancora
    adb("shell", "input", "keyevent", "HOME")
    time.sleep(2)
    adb("shell", "am", "force-stop", PKG)
    adb("shell", "am", "start", "-W", "-n", f"{PKG}/.MainActivity")
    tap_last("Regine")
    find("Puzzle 1, in corso")
    tap("Riprendi il 1")
    find("1 / 7")
    # con gli aiuti si arriva in fondo
    for _ in range(12):
        if present("Completato"):
            break
        tap("Aiuto")
    find("Completato")
    tap("Vai al 2")
    find("Regine 2")
    tap("Indietro")
    # riaperto il puzzle finito, il tasto Home riporta all'elenco dei giochi
    tap("Puzzle 1, completato")
    tap("Home")

    # ogni gioco si apre
    for name in ("Sole e Luna", "Percorso", "Mini Sudoku", "Rettangoli", "Ponti"):
        tap_last(name)
        tap("Gioca il 1")
        find(f"Tavola di {name}")
        tap("Aiuto")
        tap("Indietro")
        find("Puzzle 1, in corso")
        tap("Indietro")

    # i puzzle fatti con «Aiuto» hanno dato i primi pezzi della galleria
    tap("Galleria")
    find("Arcipelago, 0 pezzi su 9")
    tap("Metti il pezzo")
    find("Arcipelago, 1 pezzi su 9")
    check_still("galleria")

    tap("Statistiche")
    find("tempo totale di gioco")
    tap("Backup")
    find("Copia settimanale su Drive")
    check_still("backup")

    crashes = adb("logcat", "-d", "-b", "crash")
    if PKG in crashes:
        print(crashes)
        raise SystemExit("l'app è andata in errore")
    print("Prova dell'APK release superata")


if __name__ == "__main__":
    main()
