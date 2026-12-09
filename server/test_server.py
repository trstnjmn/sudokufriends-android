#!/usr/bin/env python3
"""Selbsttest für server.py – nur Python-Standardbibliothek.

Startet den Server als Subprozess, verbindet sich mit mehreren raw-WebSocket-
Clients (Mini-Implementierung) und prüft das Protokoll aus docs/PROTOCOL.md.

    python3 test_server.py
"""

import base64
import hashlib
import json
import os
import socket
import struct
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
SERVER = os.path.join(HERE, "server.py")
MAGIC = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"


def check(condition, message):
    if not condition:
        raise AssertionError(message)


# ---------------------------------------------------------------------------
# Minimaler WebSocket-Client (Client-Frames maskiert, Server-Frames unmasked)
# ---------------------------------------------------------------------------


class RawWS:
    def __init__(self, port, host="127.0.0.1", timeout=5):
        self.sock = socket.create_connection((host, port), timeout=timeout)
        self.sock.settimeout(timeout)
        self.default_timeout = timeout
        key = base64.b64encode(os.urandom(16)).decode("ascii")
        request = (
            f"GET / HTTP/1.1\r\n"
            f"Host: {host}:{port}\r\n"
            "Upgrade: websocket\r\n"
            "Connection: Upgrade\r\n"
            f"Sec-WebSocket-Key: {key}\r\n"
            "Sec-WebSocket-Version: 13\r\n\r\n"
        )
        self.sock.sendall(request.encode("ascii"))
        response = b""
        while b"\r\n\r\n" not in response:
            chunk = self.sock.recv(4096)
            if not chunk:
                raise RuntimeError("Handshake: Verbindung geschlossen")
            response += chunk
        head, rest = response.split(b"\r\n\r\n", 1)
        status = head.split(b"\r\n", 1)[0]
        check(b" 101 " in status, f"Handshake fehlgeschlagen: {status!r}")
        expected = base64.b64encode(
            hashlib.sha1((key + MAGIC).encode("ascii")).digest()
        ).decode("ascii")
        headers = {}
        for line in head.decode("iso-8859-1").split("\r\n")[1:]:
            if ":" in line:
                k, v = line.split(":", 1)
                headers[k.strip().lower()] = v.strip()
        check(
            headers.get("sec-websocket-accept") == expected,
            "Falscher Sec-WebSocket-Accept",
        )
        self.buf = bytearray(rest)
        self.pending = []  # Nachrichten, die ein expect() nicht verbraucht hat

    def close(self):
        try:
            self.sock.close()
        except OSError:
            pass

    def _recv_exact(self, count):
        while len(self.buf) < count:
            chunk = self.sock.recv(65536)
            if not chunk:
                raise ConnectionError("Verbindung geschlossen")
            self.buf.extend(chunk)
        data = bytes(self.buf[:count])
        del self.buf[:count]
        return data

    def send_frame(self, payload, opcode=0x1, fin=True):
        if isinstance(payload, str):
            payload = payload.encode("utf-8")
        size = len(payload)
        head = bytearray([(0x80 if fin else 0) | opcode])
        if size < 126:
            head.append(0x80 | size)
        elif size < 65536:
            head.append(0x80 | 126)
            head.extend(struct.pack("!H", size))
        else:
            head.append(0x80 | 127)
            head.extend(struct.pack("!Q", size))
        mask = os.urandom(4)
        masked = bytes(byte ^ mask[i % 4] for i, byte in enumerate(payload))
        self.sock.sendall(bytes(head) + mask + masked)

    def send_text(self, text):
        self.send_frame(text.encode("utf-8") if isinstance(text, str) else text)

    def send_json(self, obj):
        self.send_text(json.dumps(obj, separators=(",", ":")))

    def recv_frame(self):
        b1, b2 = self._recv_exact(2)
        fin = bool(b1 & 0x80)
        opcode = b1 & 0x0F
        masked = bool(b2 & 0x80)
        length = b2 & 0x7F
        if length == 126:
            length = struct.unpack("!H", self._recv_exact(2))[0]
        elif length == 127:
            length = struct.unpack("!Q", self._recv_exact(8))[0]
        mask = self._recv_exact(4) if masked else None
        payload = self._recv_exact(length) if length else b""
        if mask:
            payload = bytes(byte ^ mask[i % 4] for i, byte in enumerate(payload))
        return fin, opcode, payload

    def recv_text(self):
        while True:
            fin, opcode, payload = self.recv_frame()
            if opcode == 0x9:  # Ping -> Pong
                self.send_frame(payload, opcode=0xA)
                continue
            if opcode == 0xA:
                continue
            if opcode == 0x8:
                raise ConnectionError("Close-Frame vom Server")
            if opcode in (0x1, 0x2):
                parts = [payload]
                while not fin:
                    fin, part_opcode, part = self.recv_frame()
                    check(part_opcode == 0x0, "Unerwartetes Fragment")
                    parts.append(part)
                return b"".join(parts).decode("utf-8")
            raise RuntimeError(f"Unerwarteter Opcode: {opcode}")

    def recv_json(self):
        return json.loads(self.recv_text())

    def expect(self, msg_type, timeout=5):
        deadline = time.monotonic() + timeout
        skipped = []
        while True:
            if self.pending:
                msg = self.pending.pop(0)
            else:
                remaining = deadline - time.monotonic()
                if remaining <= 0:
                    self.pending = skipped + self.pending
                    raise AssertionError(
                        f"Timeout: {msg_type!r} nicht erhalten (gesehen: {skipped})"
                    )
                self.sock.settimeout(remaining)
                try:
                    msg = self.recv_json()
                except socket.timeout:
                    self.pending = skipped + self.pending
                    raise AssertionError(
                        f"Timeout: {msg_type!r} nicht erhalten (gesehen: {skipped})"
                    )
                finally:
                    self.sock.settimeout(self.default_timeout)
            if isinstance(msg, dict) and msg.get("type") == msg_type:
                self.pending = skipped + self.pending
                return msg
            skipped.append(msg)


# ---------------------------------------------------------------------------
# Testinhalte
# ---------------------------------------------------------------------------


def make_puzzle(size=9):
    step = size // 3 if size == 9 else 4
    boxes = 3 if size == 9 else 4
    solution = [
        ((row * boxes + row // boxes + col) % size) + 1
        for row in range(size)
        for col in range(size)
    ]
    givens = [0] * (size * size)
    for index in (0, 1, 2, size, size + 1, size + 2, 2 * size, 2 * size + 1):
        givens[index] = solution[index]
    return {
        "variant": "CLASSIC" if size == 9 else "BIG",
        "difficulty": "EASY",
        "size": size,
        "givens": givens,
        "solution": solution,
        "cages": [],
    }


def create_message(puzzle, mode="COOP", name="Alice"):
    return {
        "type": "create",
        "mode": mode,
        "variant": puzzle["variant"],
        "difficulty": puzzle["difficulty"],
        "name": name,
        "puzzle": puzzle,
    }


def wait_for_server(process, port, timeout=10):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if process.poll() is not None:
            output = process.stdout.read()
            raise RuntimeError(f"Server unerwartet beendet:\n{output}")
        try:
            with socket.create_connection(("127.0.0.1", port), timeout=0.2):
                return
        except OSError:
            time.sleep(0.05)
    raise RuntimeError("Server war nach 10 s nicht erreichbar")


def run_tests(port):
    puzzle9 = make_puzzle(9)
    puzzle16 = make_puzzle(16)
    empty_index = 4
    correct = puzzle9["solution"][empty_index]
    wrong = (correct % 9) + 1

    a = RawWS(port)
    b = RawWS(port)

    # Ping/Pong und robuste Fehlerbehandlung
    a.send_json({"type": "ping"})
    check(a.expect("pong")["type"] == "pong", "Kein Pong")

    bad = dict(puzzle9)
    bad["size"] = 12
    a.send_json(create_message(bad))
    check("Größe" in a.expect("error")["message"], "Falsche size nicht abgelehnt")
    bad = dict(puzzle9)
    bad["givens"] = list(puzzle9["givens"])
    bad["givens"][0] += 1
    a.send_json(create_message(bad))
    check(
        "konsistent" in a.expect("error")["message"],
        "Inkonsistente givens nicht abgelehnt",
    )
    a.send_json({"type": "ping"})
    check(a.expect("pong")["type"] == "pong", "Server nach Fehlern nicht mehr alive")

    # COOP: Raum erstellen und beitreten
    a.send_json(create_message(puzzle9))
    room_a = a.expect("room")
    code = room_a["code"]
    check(len(code) == 6 and all(c in ALPHABET for c in code), f"Ungültiger Code: {code}")
    check(room_a["self"] == "p1", "Host ist nicht p1")
    check(room_a["mode"] == "COOP", "Falscher Modus")
    check(room_a["board"] == puzzle9["givens"], "Board ist keine givens-Kopie")
    check(len(room_a["players"]) == 1, "Host fehlt in players")
    check(room_a["players"][0]["id"] == "p1", "Falsche Spieler-ID")

    b.send_json({"type": "join", "code": code.lower(), "name": "Bob"})
    room_b = b.expect("room")
    check(room_b["self"] == "p2", "Joiner ist nicht p2")
    check(room_b["board"] == puzzle9["givens"], "Joiner-Board falsch")
    for client in (a, b):
        players = client.expect("players")["players"]
        check(len(players) == 2, "Join-Broadcast fehlt")
        check([p["id"] for p in players] == ["p1", "p2"], "Falsche ID-Reihenfolge")

    # COOP: ungültige Züge -> error, kein Broadcast
    a.send_json({"type": "move", "index": 0, "value": puzzle9["solution"][0]})
    check("vorgegeben" in a.expect("error")["message"], "Gegebene Zelle akzeptiert")
    a.send_json({"type": "move", "index": empty_index, "value": wrong})
    check("Falscher" in a.expect("error")["message"], "Falscher Wert akzeptiert")
    a.send_json({"type": "move", "index": -1, "value": correct})
    check("Index" in a.expect("error")["message"], "Ungültiger Index akzeptiert")
    check(not b.pending, "Ungültige Züge wurden verteilt")

    # COOP: gültiger Zug geht an alle, inklusive Sender
    a.send_json({"type": "move", "index": empty_index, "value": correct})
    for client in (a, b):
        move = client.expect("move")
        check(
            move["index"] == empty_index
            and move["value"] == correct
            and move["player"] == "p1",
            f"Falscher Move-Broadcast: {move}",
        )

    # Aktuelles Board wird an neue Spieler verteilt
    c = RawWS(port)
    c.send_json({"type": "join", "code": code, "name": "Carol"})
    room_c = c.expect("room")
    check(room_c["board"][empty_index] == correct, "Move nicht im Board gespeichert")
    for client in (a, b, c):
        check(len(client.expect("players")["players"]) == 3, "3-Spieler-Broadcast fehlt")

    # Löschen (value=0) wird ebenfalls verteilt
    a.send_json({"type": "move", "index": empty_index, "value": 0})
    for client in (a, b, c):
        move = client.expect("move")
        check(move["value"] == 0 and move["index"] == empty_index, "Löschen fehlt")

    c2 = RawWS(port)
    c2.send_json({"type": "join", "code": code, "name": "Dave"})
    room_c2 = c2.expect("room")
    check(room_c2["board"][empty_index] == 0, "Löschen nicht im Board gespeichert")
    for client in (a, b, c, c2):
        check(len(client.expect("players")["players"]) == 4, "4-Spieler-Broadcast fehlt")
    c2.send_json({"type": "leave"})
    for client in (a, b, c):
        check(len(client.expect("players")["players"]) == 3, "Leave-Broadcast fehlt")
    c2.close()

    # Fragmentierung, kaputtes JSON, unbekannter Typ
    payload = json.dumps({"type": "ping"}).encode("utf-8")
    c.send_frame(payload[:5], opcode=0x1, fin=False)
    c.send_frame(payload[5:], opcode=0x0, fin=True)
    check(c.expect("pong")["type"] == "pong", "Fragmentierte Nachricht ignoriert")
    c.send_text("{kein json")
    check("JSON" in c.expect("error")["message"], "Kaputtes JSON nicht gemeldet")
    c.send_json({"type": "unbekannt"})
    check("Unbekannter" in c.expect("error")["message"], "Unbekannter Typ nicht gemeldet")

    c.send_json({"type": "leave"})
    for client in (a, b):
        check(len(client.expect("players")["players"]) == 2, "Leave-Broadcast fehlt")
    c.close()

    # join mit unbekanntem Code
    f = RawWS(port)
    f.send_json({"type": "join", "code": "ZZZZZZ", "name": "Nobody"})
    check("nicht gefunden" in f.expect("error")["message"], "Unbekannter Raum akzeptiert")
    f.close()

    # VERSUS: 16x16, progress, finish, Gewinner nach Zeit/Fehlern
    d = RawWS(port)
    e = RawWS(port)
    d.send_json(create_message(puzzle16, mode="VERSUS", name="Dave"))
    room_d = d.expect("room")
    versus_code = room_d["code"]
    check(room_d["mode"] == "VERSUS", "VERSUS-Modus falsch")
    check(room_d["board"] == puzzle16["givens"], "VERSUS-Board falsch")
    e.send_json({"type": "join", "code": versus_code, "name": "Eve"})
    check(e.expect("room")["self"] == "p2", "VERSUS-Joiner ist nicht p2")
    for client in (d, e):
        check(len(client.expect("players")["players"]) == 2, "VERSUS-Join fehlt")

    d.send_json({"type": "progress", "filled": 7, "mistakes": 2, "time": 30})
    for client in (d, e):
        players = client.expect("players")["players"]
        first = next(p for p in players if p["id"] == "p1")
        check(
            first["filled"] == 7 and first["mistakes"] == 2 and first["time"] == 30,
            f"Progress nicht übernommen: {first}",
        )

    d.send_json({"type": "move", "index": 4, "value": 1})
    check("COOP" in d.expect("error")["message"], "Move im VERSUS-Modus erlaubt")

    d.send_json({"type": "finish", "time": 120, "mistakes": 1})
    for client in (d, e):
        finished = client.expect("finished")
        check(finished["winnerId"] == "p1", "Erster Finisher ist nicht Gewinner")
        check(
            next(p for p in finished["players"] if p["id"] == "p1")["finished"],
            "finished-Flag fehlt",
        )
    e.send_json({"type": "finish", "time": 100, "mistakes": 5})
    for client in (e, d):
        check(client.expect("finished")["winnerId"] == "p2", "Schnellere Zeit gewinnt")
    d.send_json({"type": "finish", "time": 100, "mistakes": 0})
    for client in (d, e):
        check(
            client.expect("finished")["winnerId"] == "p1",
            "Gleichstand: wenigste Fehler gewinnt",
        )

    # Trennung räumt auf: verbleibende Spieler bekommen players
    d.close()
    players = e.expect("players")["players"]
    check([p["id"] for p in players] == ["p2"], "Getrennter Spieler blieb im Raum")

    for client in (a, b, e):
        client.close()
    print("OK: alle Protokollprüfungen bestanden")


def main():
    port = int(os.environ.get("SUDOKU_TEST_PORT", "0"))
    if port == 0:
        probe = socket.socket()
        probe.bind(("127.0.0.1", 0))
        port = probe.getsockname()[1]
        probe.close()

    env = os.environ.copy()
    env["SUDOKU_PORT"] = str(port)
    process = subprocess.Popen(
        [sys.executable, SERVER],
        env=env,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        text=True,
        cwd=HERE,
    )
    try:
        wait_for_server(process, port)
        run_tests(port)
    except Exception as exc:
        print(f"FEHLER: {exc!r}", file=sys.stderr)
        process.terminate()
        try:
            output = process.communicate(timeout=5)[0]
        except subprocess.TimeoutExpired:
            process.kill()
            output = process.communicate()[0]
        print("--- Serverausgabe ---\n" + output, file=sys.stderr)
        sys.exit(1)
    else:
        process.terminate()
        try:
            process.communicate(timeout=5)
        except subprocess.TimeoutExpired:
            process.kill()
            process.communicate()


if __name__ == "__main__":
    main()
