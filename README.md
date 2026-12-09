# Sudoku Friends für Android

Nativer Android-Klon von [sudokufriends.io](https://www.sudokufriends.io/de): Sudoku allein oder mit Freunden – als Kotlin/Jetpack-Compose-App.

## Download

[![Download APK](https://img.shields.io/badge/Download-SudokuFriends%20APK-2ea44f?style=for-the-badge&logo=android)](https://github.com/trstnjmn/sudokufriends-android/releases/latest)

[![Latest Release](https://img.shields.io/github/v/release/trstnjmn/sudokufriends-android?style=flat-square)](https://github.com/trstnjmn/sudokufriends-android/releases/latest)

Direkter Download der aktuellen Version:
[ SudokuFriends-v1.1.1.apk ](https://github.com/trstnjmn/sudokufriends-android/releases/latest/download/SudokuFriends-v1.1.1.apk)

Zur Installation „Unbekannte Apps installieren“ für Sudoku Friends erlauben. Die App prüft beim Start selbstständig auf neuere Releases und bietet den Download samt Installation an; in den Einstellungen lässt sich das deaktivieren oder manuell auslösen.

**Einmaliger Wechsel ab v1.0.4:** Ältere Releases waren mit wechselnden Debug-Schlüsseln signiert und können nicht überschrieben werden. Bitte die alte Version einmal deinstallieren und v1.0.4 (oder neuer) neu installieren. Danach behalten alle Releases denselben Signaturschlüssel (`signing/sudokufriends.jks`), und Updates funktionieren ohne Deinstallation. Erkennt die App einen Signaturkonflikt, zeigt sie einen klaren Hinweis und öffnet die DeinstallationsEinstellungen. Der Schlüssel liegt absichtlich im öffentlichen Repo, damit die CI reproduzierbar signieren kann; er ist nur für diese sideloaded App gedacht.

## Funktionen

- **Solo:** Klassisches 9×9 (6 Schwierigkeiten), 16×16 (4) und Killer Sudoku (4)
- **Spielhilfen:** Notizen/Pencilmarks, Hinweise, Undo, sofortige Richtigkeitsprüfung (im Spiel und in Einstellungen schaltbar), Timer, Pause, automatische Notizen, Hervorhebung gleicher Zahlen und verwandter Felder
- **Erfolge:** 12 freischaltbare Auszeichnungen mit Fortschritt und Teilen-Button (Einzelnerfolg oder alle auf einmal)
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

## Mehrspieler (aus der Oberfläche entfernt)

Der Mehrspieler-Modus ist aus dem Menü entfernt. Server und Protokoll bleiben im Repo (`server/`, `docs/PROTOCOL.md`), falls du ihn später wieder aktivieren möchtest. Stattdessen gibt es jetzt das Erfolgssystem mit Teilen-Funktion.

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
