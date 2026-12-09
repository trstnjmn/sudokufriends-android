# Mehrspieler über das Internet (vom eigenen Gerät)

Neu in v1.0.3: Die Android-App kann den Raum **selbst** hosten („Auf diesem Gerät hosten“). Im selben WLAN oder im Hotspot reicht der geteilte Raumlink. Für Spieler in verschiedenen Netzen braucht das Handy ebenfalls eine erreichbare Adresse – dafür eignet sich Tailscale (Link mit der `100.x.y.z`-IP des Hosts) oder ein Cloudflare-Tunnel. Ein separater Server ist dann nicht nötig.

Der nachfolgende PC-Weg (`server.py`) bleibt alternatives Angebot: Er läuft auf deinem eigenen Rechner und muss nur öffentlich erreichbar gemacht werden. Die App verbindet sich dann unter Einstellungen → Serveradresse per `wss://…`.

## Variante 1: Cloudflare Tunnel (empfohlen, kein Port-Forwarding)

Du brauchst keine eigene Domain und musst keine Ports am Router öffnen.

1. Server starten:
   ```bash
   cd server
   python3 server.py
   ```
2. In einem zweiten Terminal `cloudflared` starten:
   ```bash
   cloudflared tunnel --url http://localhost:8765
   ```
   Ausgabe: `https://xxxx-xxxx.trycloudflare.com` – das ist deine öffentliche Adresse.
3. In der App: **Einstellungen → Serveradresse** auf `wss://xxxx-xxxx.trycloudflare.com` setzen.
4. Raum erstellen und den **Raumlink teilen**. Freunde tippen darauf und treten automatisch bei – inklusive Serveradresse.

Alternativ geht beides mit einem Befehl:

```bash
./start_internet.sh
```

⚠️ Die kostenlose Quick-Tunnel-URL ändert sich bei jedem Neustart. Für eine feste Adresse einen benannten Tunnel mit eigener Domain nutzen:

```yaml
# ~/.cloudflared/config.yml
tunnel: sudokufriends
credentials-file: /home/user/.cloudflared/<id>.json
ingress:
  - hostname: sudoku.example.com
    service: http://localhost:8765
  - service: http_status:404
```

```bash
cloudflared tunnel run sudokufriends
```

In der App dann `wss://sudoku.example.com`.

## Variante 2: Tailscale (privat, sehr einfach)

Wenn alle Spieler im selben Tailnet sind, sind keine öffentlichen Ports nötig:

1. Tailscale auf dem Server-Rechner und auf allen Geräten installieren.
2. `python3 server.py` starten.
3. In der App `ws://<TAILSCALE-IP>:8765` eintragen (z. B. `ws://100.x.y.z:8765`).

Der Datenverkehr läuft Ende-zu-Ende verschlüsselt durch das Tailscale-Netzwerk.

## Variante 3: Port-Forwarding + Reverse Proxy (eigene Domain)

Port 8765 am Router an den Rechner weiterleiten, DNS auf die öffentliche IP zeigen lassen und z. B. Caddy mit automatischem HTTPS davor setzen:

```caddyfile
sudoku.example.com {
    reverse_proxy localhost:8765
}
```

In der App: `wss://sudoku.example.com`.

## Hinweise

- Der Server selbst spricht nur unverschlüsseltes `ws`. Für `wss://` immer einen Reverse Proxy oder Tunnel davor schalten.
- Es gibt keine Anmeldung: Wer den 6-stelligen Raumcode hat, kann beitreten. Den Link nur an Freunde teilen und den Tunnel bei Bedarf beenden.
- Die Rätsel werden vom Host generiert und an den Server gesendet; der Server speichert nichts dauerhaft.
- Ohne Tunnel/Port-Forwarding funktioniert Mehrspieler weiterhin lokal im WLAN (`ws://<LAN-IP>:8765`).
