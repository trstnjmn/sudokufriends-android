# Sudoku-Friends-Mehrspielerserver

Kleiner WebSocket-Server für Räume, reine Python-Standardbibliothek (kein `pip` nötig, Python 3.8+).

## Start

```sh
cd server
python3 server.py
```

Läuft auf Port **8765/TCP**, gebunden an `0.0.0.0`. Optional `SUDOKU_PORT=9000 python3 server.py` (z. B. für Tests).

## Firewall / Serveradresse

- Port 8765 (TCP) in der Firewall für eingehende Verbindungen freigeben.
- Emulator: `ws://10.0.2.2:8765` — physisches Gerät im selben WLAN: `ws://<IP-des-PCs>:8765`.
- Adresse in der App unter **Settings → Serveradresse** eintragen.

## Protokoll

JSON-Nachrichten über WebSocket, verbindlich beschrieben in [`docs/PROTOCOL.md`](../docs/PROTOCOL.md). Der Client sendet alle 20 s `{"type":"ping"}` und erhält `{"type":"pong"}`. Räume: 6-stelliger Code, maximal 8 Spieler, Spieler-IDs `p1`, `p2`, …

- **COOP**: alle teilen ein Brett; der Server prüft Züge gegen `givens`/`solution` und verteilt gültige Züge an alle.
- **VERSUS**: jedes Gerät hat sein eigenes Brett; der Server verteilt nur `players`/`finished`. Gewinner = kleinste Zeit, bei Gleichstand wenigste Fehler.

## Selbsttest

```sh
cd server
python3 test_server.py
```

Startet den Server als Subprozess und prüft Handshake, Rollen, Züge, Fortschritt, Ziel, Ping/Pong, Fehlerfälle und Fragmentierung mit zwei (bzw. mehreren) raw-WebSocket-Clients.
