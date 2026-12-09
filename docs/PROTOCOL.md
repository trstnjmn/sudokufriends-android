# Mehrspieler-Protokoll (WebSocket, JSON)

Default-Port: 8765. Alle Nachrichten sind JSON-Objekte mit einem Feld `type`.

## Rätsel-Objekt

```json
{
  "variant": "CLASSIC",        // CLASSIC | BIG | KILLER
  "difficulty": "EASY",        // EASY | MEDIUM | ADVANCED | HARD | EXPERT | INSANE
  "size": 9,                   // 9 oder 16
  "givens": [0,0,...],         // Länge size*size; 0 = leer
  "solution": [1,2,...],       // Länge size*size
  "cages": [{"cells":[0,1],"sum":3}]  // nur KILLER, sonst []
}
```

## Client → Server

| Typ | Felder | Beschreibung |
|---|---|---|
| `create` | `mode` (`COOP`\|`VERSUS`), `variant`, `difficulty`, `name`, `puzzle` | Raum erstellen; Puzzle wird vom Host generiert und an den Server gesendet |
| `join` | `code`, `name` | Raum beitreten |
| `move` | `index`, `value` | Nur COOP: Zug auf dem gemeinsamen Feld (0 = löschen) |
| `progress` | `filled`, `mistakes`, `time` | Nur VERSUS: Fortschritt melden |
| `finish` | `time`, `mistakes` | Nur VERSUS: Rennen beenden |
| `leave` | – | Raum verlassen |

## Server → Client

| Typ | Felder | Beschreibung |
|---|---|---|
| `room` | `code`, `self` ( Spieler-ID ), `mode`, `puzzle`, `board` (COOP), `players` | Bestätigung für create/join |
| `players` | `players` | Aktualisierte Spielerliste |
| `move` | `index`, `value`, `player` | Fremder Zug im COOP-Modus |
| `finished` | `winnerId`, `players` | Rennen beendet; Gewinner = erste/r mit minimaler Zeit |
| `error` | `message` | Fehler (z. B. `Raum nicht gefunden`, `Raum ist voll`) |

`players`-Eintrag:

```json
{"id":"p1","name":"Alice","filled":0,"mistakes":0,"time":0,"finished":false}
```

## Regeln

- Raumcode: 6 Zeichen `[A-Z0-9]`, ohne `0`, `O`, `1`, `I`.
- Maximal 8 Spieler pro Raum.
- COOP: Server prüft `index` gegen `givens` und `value` gegen `solution`; ungültige Züge werden mit `error` abgelehnt und nicht verteilt.
- VERSUS: Server verteilt nur `players`/`finished`; jedes Gerät hat sein eigenes Brett.
- Spieler-IDs: `p1`, `p2`, … in Beitrittsreihenfolge.
- Der Raum bleibt bestehen, solange mindestens ein Spieler verbunden ist; Host-Wechsel ist nicht nötig.
- Ping/Pong: Client sendet alle 20 s `{"type":"ping"}`, Server antwortet `{"type":"pong"}`.
