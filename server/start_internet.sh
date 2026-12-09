#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

if command -v cloudflared >/dev/null 2>&1; then
    CLOUDFLARED=cloudflared
elif [ -x ./cloudflared ]; then
    CLOUDFLARED=./cloudflared
else
    echo "cloudflared wird heruntergeladen ..."
    curl -fsSL -o cloudflared \
        https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-amd64
    chmod +x cloudflared
    CLOUDFLARED=./cloudflared
fi

python3 server.py &
SERVER_PID=$!
trap 'kill "$SERVER_PID" 2>/dev/null || true' EXIT

echo "Server läuft auf port 8765."
echo "Kopiere die https://...-URL aus der Ausgabe und trage in der App"
echo "Einstellungen -> Serveradresse  wss://<die-url-ohne-https>  ein."
echo ""

"$CLOUDFLARED" tunnel --url http://localhost:8765
