#!/usr/bin/env python3
"""Minimaler WebSocket-Server für Sudoku Friends (nur Python-Standardbibliothek).

Implementiert den Handshake und das Framing selbst (RFC 6455, unmasked Serverframes)
und das Mehrspieler-Protokoll aus docs/PROTOCOL.md.

Start: python3 server.py      (Port 8765, bind 0.0.0.0)
Optional: SUDOKU_PORT=<port> python3 server.py  (z. B. für Tests)
"""

from __future__ import annotations

import asyncio
import base64
import hashlib
import json
import math
import os
import secrets
import struct
from dataclasses import dataclass, field
from typing import Any, Dict, List, Optional, Tuple

HOST = "0.0.0.0"
PORT = int(os.environ.get("SUDOKU_PORT", "8765"))
WS_MAGIC = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"

# Ohne 0/O/1/I – wie im Protokoll gefordert.
CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
MAX_PLAYERS = 8
MAX_PAYLOAD = 1 << 20  # 1 MiB pro Frame, Schutz gegen Speicher-Missbrauch
VARIANTS = {"CLASSIC", "BIG", "KILLER"}
DIFFICULTIES = {"EASY", "MEDIUM", "ADVANCED", "HARD", "EXPERT", "INSANE"}


def log(message: str) -> None:
    print(f"[sudoku-server] {message}", flush=True)


def is_int(value: Any) -> bool:
    return isinstance(value, int) and not isinstance(value, bool)


def is_number(value: Any) -> bool:
    return (
        isinstance(value, (int, float))
        and not isinstance(value, bool)
        and math.isfinite(value)
    )


class ProtocolError(Exception):
    """Ungültiges WebSocket-Frame."""


# ---------------------------------------------------------------------------
# WebSocket-Framing (eigene Implementierung, keine externen Pakete)
# ---------------------------------------------------------------------------


async def websocket_handshake(reader: asyncio.StreamReader, writer: asyncio.StreamWriter) -> bool:
    """HTTP-Upgrade durchführen. False => Verbindung verwerfen."""
    try:
        raw = await asyncio.wait_for(reader.readuntil(b"\r\n\r\n"), timeout=10)
    except (asyncio.IncompleteReadError, asyncio.LimitOverrunError, asyncio.TimeoutError):
        return False

    if len(raw) > 16384:
        writer.write(
            b"HTTP/1.1 431 Request Header Fields Too Large\r\nConnection: close\r\n\r\n"
        )
        return False

    try:
        lines = raw.decode("iso-8859-1").split("\r\n")
        request = lines[0].split()
        if len(request) < 2 or request[0].upper() != "GET":
            raise ValueError("no GET request")

        headers: Dict[str, str] = {}
        for line in lines[1:]:
            if ":" in line:
                key, value = line.split(":", 1)
                headers[key.strip().lower()] = value.strip()

        if "websocket" not in headers.get("upgrade", "").lower():
            raise ValueError("missing Upgrade")
        if "upgrade" not in headers.get("connection", "").lower():
            raise ValueError("missing Connection: Upgrade")

        key = headers.get("sec-websocket-key")
        if not key:
            raise ValueError("missing Sec-WebSocket-Key")
        version = headers.get("sec-websocket-version")
        if version is not None and version != "13":
            writer.write(
                b"HTTP/1.1 426 Upgrade Required\r\n"
                b"Sec-WebSocket-Version: 13\r\nConnection: close\r\n\r\n"
            )
            return False
        if len(base64.b64decode(key, validate=True)) != 16:
            raise ValueError("bad Sec-WebSocket-Key")
        accept = base64.b64encode(
            hashlib.sha1((key + WS_MAGIC).encode("ascii")).digest()
        ).decode("ascii")
    except Exception:
        writer.write(b"HTTP/1.1 400 Bad Request\r\nConnection: close\r\n\r\n")
        try:
            await writer.drain()
        except Exception:
            pass
        return False

    response = (
        "HTTP/1.1 101 Switching Protocols\r\n"
        "Upgrade: websocket\r\n"
        "Connection: Upgrade\r\n"
        f"Sec-WebSocket-Accept: {accept}\r\n\r\n"
    )
    writer.write(response.encode("ascii"))
    await writer.drain()
    return True


async def read_frame(
    reader: asyncio.StreamReader,
) -> Tuple[bool, int, bytes, bool]:
    """Ein Client-Frame lesen: (fin, opcode, payload, masked)."""
    head = await reader.readexactly(2)
    fin = bool(head[0] & 0x80)
    opcode = head[0] & 0x0F
    masked = bool(head[1] & 0x80)
    length = head[1] & 0x7F

    if length == 126:
        length = struct.unpack("!H", await reader.readexactly(2))[0]
    elif length == 127:
        length = struct.unpack("!Q", await reader.readexactly(8))[0]
        if length >> 63:
            raise ProtocolError("Payload-Länge ungültig")
    if length > MAX_PAYLOAD:
        raise ProtocolError("Payload zu groß")

    mask = await reader.readexactly(4) if masked else None
    payload = await reader.readexactly(length) if length else b""
    if mask is not None:
        payload = bytes(byte ^ mask[i & 3] for i, byte in enumerate(payload))
    return fin, opcode, payload, masked


def build_frame(opcode: int, payload: bytes, fin: bool = True) -> bytes:
    """Server-Frame bauen (immer unmasked)."""
    if opcode in (0x8, 0x9, 0xA) and len(payload) > 125:
        raise ProtocolError("Control-Frame zu groß")
    header = bytearray([(0x80 if fin else 0) | opcode])
    size = len(payload)
    if size < 126:
        header.append(size)
    elif size < 65536:
        header.append(126)
        header.extend(struct.pack("!H", size))
    else:
        header.append(127)
        header.extend(struct.pack("!Q", size))
    return bytes(header) + payload


# ---------------------------------------------------------------------------
# Zustand
# ---------------------------------------------------------------------------


@dataclass
class Player:
    id: str
    name: str
    client: "Client"
    filled: int = 0
    mistakes: int = 0
    time: float = 0
    finished: bool = False

    def to_dict(self) -> Dict[str, Any]:
        return {
            "id": self.id,
            "name": self.name,
            "filled": self.filled,
            "mistakes": self.mistakes,
            "time": self.time,
            "finished": self.finished,
        }


@dataclass
class Room:
    code: str
    mode: str
    puzzle: Dict[str, Any]
    size: int
    givens: List[int]
    solution: List[int]
    board: List[int]
    players: List[Player] = field(default_factory=list)
    next_number: int = 1

    def add_player(self, name: str, client: "Client") -> Player:
        player = Player(id=f"p{self.next_number}", name=name, client=client)
        self.next_number += 1
        self.players.append(player)
        return player


class Client:
    def __init__(
        self,
        reader: asyncio.StreamReader,
        writer: asyncio.StreamWriter,
        server: "SudokuServer",
    ) -> None:
        self.reader = reader
        self.writer = writer
        self.server = server
        self.room: Optional[Room] = None
        self.player: Optional[Player] = None
        self._send_lock = asyncio.Lock()

    async def send_frame(self, opcode: int, payload: bytes, fin: bool = True) -> None:
        frame = build_frame(opcode, payload, fin)
        async with self._send_lock:
            self.writer.write(frame)
            # Drain mit Timeout: ein langsamer Client darf den Eventloop nicht blockieren.
            await asyncio.wait_for(self.writer.drain(), timeout=5)

    async def send_json(self, obj: Dict[str, Any]) -> None:
        payload = json.dumps(obj, separators=(",", ":"), ensure_ascii=False).encode(
            "utf-8"
        )
        await self.send_frame(0x1, payload)

    async def send_pong(self, payload: bytes = b"") -> None:
        await self.send_frame(0xA, payload)

    async def send_close(self, code: int = 1000, payload: bytes = b"") -> None:
        try:
            await self.send_frame(0x8, struct.pack("!H", code) + payload[:123])
        except Exception:
            pass


# ---------------------------------------------------------------------------
# Protokoll-Validierung
# ---------------------------------------------------------------------------


def clean_name(value: Any) -> str:
    if isinstance(value, str) and value.strip():
        return value.strip()[:32]
    return "Spieler"


def validate_puzzle(puzzle: Any) -> Tuple[Optional[Dict[str, Any]], Optional[str]]:
    if not isinstance(puzzle, dict):
        return None, "Puzzle muss ein Objekt sein"

    size = puzzle.get("size")
    if not is_int(size) or size not in (9, 16):
        return None, "Ungültige Puzzle-Größe (nur 9 oder 16)"

    givens = puzzle.get("givens")
    solution = puzzle.get("solution")
    if not isinstance(givens, list) or not isinstance(solution, list):
        return None, "givens und solution müssen Listen sein"
    total = size * size
    if len(givens) != total or len(solution) != total:
        return None, f"givens/solution müssen {total} Elemente haben"

    for value in givens:
        if not is_int(value) or value < 0 or value > size:
            return None, "Ungültiger Wert in givens"
    for value in solution:
        if not is_int(value) or value < 0 or value > size:
            return None, "Ungültiger Wert in solution"
    for given, solved in zip(givens, solution):
        if given != 0 and given != solved:
            return None, "givens sind nicht mit der Lösung konsistent"

    variant = puzzle.get("variant", "CLASSIC")
    difficulty = puzzle.get("difficulty", "EASY")
    if not isinstance(variant, str) or variant not in VARIANTS:
        variant = "CLASSIC"
    if not isinstance(difficulty, str) or difficulty not in DIFFICULTIES:
        difficulty = "EASY"
    cages = puzzle.get("cages")
    if not isinstance(cages, list):
        cages = []

    normalized = {
        "variant": variant,
        "difficulty": difficulty,
        "size": size,
        "givens": list(givens),
        "solution": list(solution),
        "cages": cages,
    }
    return normalized, None


# ---------------------------------------------------------------------------
# Raumlogik
# ---------------------------------------------------------------------------


class SudokuServer:
    def __init__(self) -> None:
        self.rooms: Dict[str, Room] = {}

    def generate_code(self) -> str:
        while True:
            code = "".join(secrets.choice(CODE_ALPHABET) for _ in range(6))
            if code not in self.rooms:
                return code

    @staticmethod
    def room_payload(room: Room, self_id: str) -> Dict[str, Any]:
        return {
            "type": "room",
            "code": room.code,
            "self": self_id,
            "mode": room.mode,
            "puzzle": room.puzzle,
            "board": list(room.board),
            "players": [player.to_dict() for player in room.players],
        }

    @staticmethod
    def players_payload(room: Room) -> Dict[str, Any]:
        return {
            "type": "players",
            "players": [player.to_dict() for player in room.players],
        }

    async def broadcast(self, room: Room, obj: Dict[str, Any]) -> None:
        for player in list(room.players):
            try:
                await player.client.send_json(obj)
            except Exception as exc:
                log(f"Senden an {player.id} fehlgeschlagen: {exc!r}")

    async def send_error(self, client: Client, message: str) -> None:
        try:
            await client.send_json({"type": "error", "message": str(message)})
        except Exception:
            pass

    async def remove_player(self, client: Client) -> None:
        room, player = client.room, client.player
        if room is None or player is None:
            return
        client.room = None
        client.player = None
        if player in room.players:
            room.players.remove(player)
        if not room.players:
            self.rooms.pop(room.code, None)
            log(f"Raum {room.code} aufgelöst")
        else:
            await self.broadcast(room, self.players_payload(room))

    # --- Nachrichten -------------------------------------------------------

    async def handle(self, client: Client, msg: Dict[str, Any]) -> None:
        typ = msg.get("type")
        if not isinstance(typ, str):
            await self.send_error(client, "Nachricht ohne Typ")
            return
        typ = typ.strip()
        if typ == "ping":
            try:
                await client.send_json({"type": "pong"})
            except Exception:
                pass
        elif typ == "create":
            await self.handle_create(client, msg)
        elif typ == "join":
            await self.handle_join(client, msg)
        elif typ == "move":
            await self.handle_move(client, msg)
        elif typ == "progress":
            await self.handle_progress(client, msg)
        elif typ == "finish":
            await self.handle_finish(client, msg)
        elif typ == "leave":
            await self.remove_player(client)
        else:
            await self.send_error(client, f"Unbekannter Nachrichtentyp: {typ[:40]}")

    async def handle_create(self, client: Client, msg: Dict[str, Any]) -> None:
        if client.room is not None:
            await self.send_error(client, "Du bist bereits in einem Raum")
            return
        mode = msg.get("mode")
        mode = mode.upper() if isinstance(mode, str) else ""
        if mode not in ("COOP", "VERSUS"):
            await self.send_error(client, "Ungültiger Modus (COOP oder VERSUS)")
            return
        puzzle, error = validate_puzzle(msg.get("puzzle"))
        if error is not None or puzzle is None:
            await self.send_error(client, error or "Ungültiges Puzzle")
            return

        code = self.generate_code()
        room = Room(
            code=code,
            mode=mode,
            puzzle=puzzle,
            size=puzzle["size"],
            givens=list(puzzle["givens"]),
            solution=list(puzzle["solution"]),
            board=list(puzzle["givens"]),
        )
        self.rooms[code] = room
        player = room.add_player(clean_name(msg.get("name")), client)
        client.room, client.player = room, player
        await client.send_json(self.room_payload(room, player.id))
        log(f"Raum {code} erstellt ({mode}, {player.name})")

    async def handle_join(self, client: Client, msg: Dict[str, Any]) -> None:
        if client.room is not None:
            await self.send_error(client, "Du bist bereits in einem Raum")
            return
        code = msg.get("code")
        code = code.strip().upper() if isinstance(code, str) else ""
        room = self.rooms.get(code)
        if room is None:
            await self.send_error(client, "Raum nicht gefunden")
            return
        if len(room.players) >= MAX_PLAYERS:
            await self.send_error(client, "Raum ist voll")
            return

        player = room.add_player(clean_name(msg.get("name")), client)
        client.room, client.player = room, player
        await client.send_json(self.room_payload(room, player.id))
        await self.broadcast(room, self.players_payload(room))
        log(f"{player.name} ist Raum {code} beigetreten")

    async def handle_move(self, client: Client, msg: Dict[str, Any]) -> None:
        room, player = client.room, client.player
        if room is None or player is None:
            await self.send_error(client, "Du bist in keinem Raum")
            return
        if room.mode != "COOP":
            await self.send_error(client, "Züge sind nur im COOP-Modus erlaubt")
            return

        index, value = msg.get("index"), msg.get("value")
        if not is_int(index) or index < 0 or index >= len(room.board):
            await self.send_error(client, "Ungültiger Index")
            return
        if not is_int(value) or value < 0 or value > room.size:
            await self.send_error(client, "Ungültiger Wert")
            return
        if room.givens[index] != 0:
            await self.send_error(client, "Zelle ist vorgegeben")
            return
        if value != 0 and value != room.solution[index]:
            await self.send_error(client, "Falscher Wert")
            return

        room.board[index] = value
        await self.broadcast(
            room,
            {
                "type": "move",
                "index": index,
                "value": value,
                "player": player.id,
            },
        )

    async def handle_progress(self, client: Client, msg: Dict[str, Any]) -> None:
        room, player = client.room, client.player
        if room is None or player is None:
            await self.send_error(client, "Du bist in keinem Raum")
            return
        if room.mode != "VERSUS":
            await self.send_error(client, "Fortschritt ist nur im VERSUS-Modus erlaubt")
            return

        filled = msg.get("filled", player.filled)
        mistakes = msg.get("mistakes", player.mistakes)
        time = msg.get("time", player.time)
        if not is_int(filled) or filled < 0:
            await self.send_error(client, "Ungültiger filled-Wert")
            return
        if not is_int(mistakes) or mistakes < 0:
            await self.send_error(client, "Ungültiger mistakes-Wert")
            return
        if not is_number(time) or time < 0:
            await self.send_error(client, "Ungültiger time-Wert")
            return

        player.filled, player.mistakes, player.time = filled, mistakes, time
        await self.broadcast(room, self.players_payload(room))

    async def handle_finish(self, client: Client, msg: Dict[str, Any]) -> None:
        room, player = client.room, client.player
        if room is None or player is None:
            await self.send_error(client, "Du bist in keinem Raum")
            return
        if room.mode != "VERSUS":
            await self.send_error(client, "Ziel ist nur im VERSUS-Modus erlaubt")
            return

        time = msg.get("time", player.time)
        mistakes = msg.get("mistakes", player.mistakes)
        if not is_number(time) or time < 0:
            await self.send_error(client, "Ungültiger time-Wert")
            return
        if not is_int(mistakes) or mistakes < 0:
            await self.send_error(client, "Ungültiger mistakes-Wert")
            return

        player.time, player.mistakes, player.finished = time, mistakes, True
        finished = [p for p in room.players if p.finished]
        # Gewinner: minimale Zeit, bei Gleichstand die wenigsten Fehler.
        winner = min(finished, key=lambda p: (p.time, p.mistakes, p.id)) if finished else None
        await self.broadcast(
            room,
            {
                "type": "finished",
                "winnerId": winner.id if winner else None,
                "players": [p.to_dict() for p in room.players],
            },
        )

    async def on_text(self, client: Client, data: bytes) -> None:
        """Eine (zusammengesetzte) Textnachricht verarbeiten – keine Exception nach außen."""
        try:
            text = data.decode("utf-8")
        except UnicodeDecodeError:
            await self.send_error(client, "Ungültiges UTF-8")
            return
        try:
            msg = json.loads(text)
        except (json.JSONDecodeError, ValueError):
            await self.send_error(client, "Ungültiges JSON")
            return
        if not isinstance(msg, dict):
            await self.send_error(client, "Nachricht muss ein JSON-Objekt sein")
            return
        try:
            await self.handle(client, msg)
        except Exception as exc:
            log(f"Fehler beim Verarbeiten einer Nachricht: {exc!r}")
            await self.send_error(client, f"Interner Fehler: {exc}")


# ---------------------------------------------------------------------------
# Verbindung
# ---------------------------------------------------------------------------


async def client_loop(client: Client) -> None:
    if not await websocket_handshake(client.reader, client.writer):
        return

    fragment_opcode: Optional[int] = None  # 1 = Text sammeln, 2 = Binary verwerfen
    parts: List[bytes] = []

    while True:
        try:
            fin, opcode, payload, masked = await read_frame(client.reader)
        except (asyncio.IncompleteReadError, ProtocolError) as exc:
            log(f"Framefehler: {exc}")
            break

        if not masked:
            await client.send_close(1002, b"client frames must be masked")
            break

        if opcode == 0x8:  # Close
            try:
                await client.send_close(1000, payload[:123])
            except Exception:
                pass
            break
        if opcode == 0x9:  # Ping -> Pong
            try:
                await client.send_pong(payload)
            except Exception:
                break
            continue
        if opcode == 0xA:  # Pong
            continue

        if opcode in (0x1, 0x2):
            if fragment_opcode is not None:
                fragment_opcode, parts = None, []
                await client.send_error(client, "Unvollständige Fragmentierung")
            if opcode == 0x2:
                await client.send_error(client, "Binärframes werden nicht unterstützt")
                if not fin:
                    fragment_opcode, parts = 2, []
                continue
            if fin:
                await client.server.on_text(client, payload)
            else:
                fragment_opcode, parts = 1, [payload]
            continue

        if opcode == 0x0:  # Fortsetzung
            if fragment_opcode is None:
                await client.send_error(client, "Unerwartetes Continue-Frame")
                continue
            parts.append(payload)
            if fin:
                data = b"".join(parts)
                kind = fragment_opcode
                fragment_opcode, parts = None, []
                if kind == 1:
                    await client.server.on_text(client, data)
            continue

        await client.send_error(client, f"Unbekannter Frame-Opcode: {opcode}")


async def serve_client(
    reader: asyncio.StreamReader, writer: asyncio.StreamWriter, server: SudokuServer
) -> None:
    client = Client(reader, writer, server)
    try:
        await client_loop(client)
    except Exception as exc:
        log(f"Verbindungsfehler: {exc!r}")
    finally:
        try:
            await server.remove_player(client)
        except Exception as exc:
            log(f"Fehler beim Aufräumen: {exc!r}")
        writer.close()
        try:
            await asyncio.wait_for(writer.wait_closed(), timeout=2)
        except Exception:
            pass


async def main() -> None:
    server = SudokuServer()
    srv = await asyncio.start_server(
        lambda reader, writer: serve_client(reader, writer, server),
        HOST,
        PORT,
        limit=1 << 20,
        reuse_address=True,
    )
    log(f"WebSocket-Server läuft auf ws://{HOST}:{PORT}")
    async with srv:
        await srv.serve_forever()


if __name__ == "__main__":
    try:
        asyncio.run(main())
    except KeyboardInterrupt:
        pass
