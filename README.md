# Sudoku Friends für Android

Nativer Android-Klon von [sudokufriends.io](https://www.sudokufriends.io/de): Sudoku allein oder mit Freunden – als Kotlin/Jetpack-Compose-App.

## Download

[![Download APK](https://img.shields.io/badge/Download-SudokuFriends%20APK-2ea44f?style=for-the-badge&logo=android)](https://github.com/trstnjmn/sudokufriends-android/releases/latest)

[![Latest Release](https://img.shields.io/github/v/release/trstnjmn/sudokufriends-android?style=flat-square)](https://github.com/trstnjmn/sudokufriends-android/releases/latest)

Direkter Download der aktuellen Version:
[ SudokuFriends-v1.0.5.apk ](https://github.com/trstnjmn/sudokufriends-android/releases/latest/download/SudokuFriends-v1.0.5.apk)

Zur Installation „Unbekannte Apps installieren“ für Sudoku Friends erlauben. Die App prüft beim Start selbstständig auf neuere Releases und bietet den Download samt Installation an; in den Einstellungen lässt sich das deaktivieren oder manuell auslösen.

**Einmaliger Wechsel ab v1.0.4:** Ältere Releases waren mit wechselnden Debug-Schlüsseln signiert und können nicht überschrieben werden. Bitte die alte Version einmal deinstallieren und v1.0.4 (oder neuer) neu installieren. Danach behalten alle Releases denselben Signaturschlüssel (`signing/sudokufriends.jks`), und Updates funktionieren ohne Deinstallation. Erkennt die App einen Signaturkonflikt, zeigt sie einen klaren Hinweis und öffnet die DeinstallationsEinstellungen. Der Schlüssel liegt absichtlich im öffentlichen Repo, damit die CI reproduzierbar signieren kann; er ist nur für diese sideloaded App gedacht.

## Funktionen

- **Solo:** Klassisches 9×9 (6 Schwierigkeiten), 16×16 (4) und Killer Sudoku (4)
- **Spielhilfen:** Notizen/Pencilmarks, Hinweise, Undo, Fehleranzeige, Timer, Pause, automatische Notizen, Hervorhebung gleicher Zahlen und verwandter Felder
- **Multiplayer:** Kooperativ (gemeinsames Feld, Echtzeit-Züge) und 1v1/Gruppenrennen (eigenes Feld, Zeit & Fehler, Gewinnerliste); Räume können auf dem eigenen Android-Gerät gehostet werden – ohne separaten Server
- **Profil:** Spielername, Statistiken, Bestzeit
- **Lernen:** 10 deutsche Lektionen zu Grundregeln und Strategien
- **Updates:** Automatischer Check der GitHub-Releases (täglich, abschaltbar), Download und Installationsdialog direkt in der App
- **Einstellungen:** Theme-Modus (System / Dunkel / Hell, appweit konsistent), Hilfen, Serveradresse

Die Rätsel werden lokal auf dem Gerät erzeugt (inklusive Eindeutigkeitsprüfung); Solo funktioniert vollständig offline.

## Build

Voraussetzungen: JDK 17+ (hier JDK 21), Android SDK mit Platform 36 und Build-Tools 36.0.0.

```bash
./build.sh :app:assembleRelease   # signiertes Release: app/build/outputs/apk/release/SudokuFriends-v1.0.2.apk
./build.sh :app:assembleDebug     # Debug-Build
./build.sh test                   # JVM-Unit-Tests der Rätsel-Logik
./build.sh :app:installDebug      # auf verbundenem Gerät/Emulator installieren
```

Für Release-Signaturen liegt ein lokal generierter Keystore `sudokufriends.jks` mit den Zugangsdaten in `keystore.properties` im Projektroot. Beide Dateien sind per `.gitignore` vom Repo ausgeschlossen. Ohne diese Dateien baut nur der Debug-Build; das Release-Signing wird dann übersprungen.

`build.sh` findet das JDK automatisch; alternativ `JAVA_HOME=... ./gradlew ...` nutzen.
In Android Studio: Projektordner öffnen, Gradle-Sync, Run.

## Mehrspieler-Server

Für Koop und Rennen wird ein WebSocket-Server benötigt (Python 3, keine externen Pakete):

```bash
cd server
python3 server.py          # 0.0.0.0:8765
python3 test_server.py     # Protokoll-Selbsttest
```

In der App unter **Einstellungen → Serveradresse** die erreichbare URL eintragen:

- Emulator: `ws://10.0.2.2:8765`
- Physisches Gerät im selben WLAN: `ws://<LAN-IP-des-PCs>:8765`
- Für Internetbetrieb: HTTP(S)-Server mit WebSocket-Support und `wss://…`

Raum erstellen → **Raumlink teilen** → Freunde treten per Klick bei (Code und Serveradresse sind im Link enthalten). Alternativ genügt der 6-stellige Code. Maximal 8 Spieler. Das Protokoll steht in `docs/PROTOCOL.md`.

**Raum auf dem Android-Gerät hosten:** Start → „Auf diesem Gerät hosten“. Die App betreibt einen WebSocket-Server im Vordergrunddienst; Freunde treten über den geteilten Raumlink bei. Im selben WLAN oder im Handy-Hotspot funktioniert das ohne alles Weitere. Der Raumlink enthält die LAN-IP des Geräts. Die App muss während des Spiels geöffnet bleiben (dauerhafte Benachrichtigung). Der Port ist in den Einstellungen einstellbar.

**Über das Internet spielen:** Ohne eigenen Server geht das mit Tailscale (alle installieren es, der Host teilt seine Tailscale-IP im Link) oder einem Cloudflare-Tunnel direkt auf dem Gerät. Alternativ kann der Python-Server auf einem PC mit `server/start_internet.sh` betrieben werden. Details in `server/INTERNET.md`.

## Projektstruktur

| Pfad | Inhalt |
|---|---|
| `app/src/main/java/de/sudokufriends/android/core` | Modell, Generator, Solver, Spielzustand |
| `app/src/main/java/de/sudokufriends/android/ui` | Compose-Oberfläche |
| `app/src/main/java/de/sudokufriends/android/net` | WebSocket-Client und Protokoll |
| `app/src/main/java/de/sudokufriends/android/data` | Einstellungen und Profil |
| `app/src/main/java/de/sudokufriends/android/content` | Lernlektionen |
| `server/` | Mehrspieler-Server und Selbsttest |
| `docs/` | Architektur und Protokoll |

## Hinweise

- Die Website selbst wird nicht eingebettet; es ist eine eigenständige App mit gleicher Funktionalität.
- Ohne erreichbaren Server sind Solo-Modi uneingeschränkt nutzbar; Multiplayer zeigt einen Verbindungsfehler.
- Die Certificate-/Netzwerk-Konfiguration erlaubt `ws://` im lokalen Netzwerk (`usesCleartextTraffic`).
