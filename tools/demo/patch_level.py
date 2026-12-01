"""Patches a 1.12 level.dat for single-player use: LevelName, allowCommands=1, GameType (0 survival).

Usage: python -I patch_level.py <level.dat> <name> <gametype>
Works on the raw NBT bytes: each tag is found by its type byte, name length and name.
"""
import gzip
import struct
import sys


def patch(path, name, gametype):
    with gzip.open(path, "rb") as fh:
        data = fh.read()

    def find(tag_type, key):
        k = key.encode("utf-8")
        needle = bytes([tag_type]) + struct.pack(">H", len(k)) + k
        i = data.find(needle)
        if i < 0:
            raise SystemExit("tag not found: " + key)
        return i + len(needle)

    p = find(1, "allowCommands")
    data = data[:p] + b"\x01" + data[p + 1:]
    p = find(3, "GameType")
    data = data[:p] + struct.pack(">i", gametype) + data[p + 4:]
    p = find(8, "LevelName")
    old_len = struct.unpack(">H", data[p:p + 2])[0]
    new = name.encode("utf-8")
    data = data[:p] + struct.pack(">H", len(new)) + new + data[p + 2 + old_len:]

    with gzip.open(path, "wb") as fh:
        fh.write(data)
    print("patched", path)


patch(sys.argv[1], sys.argv[2], int(sys.argv[3]))
