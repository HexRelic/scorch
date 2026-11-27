#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 HexRelic
"""Checks that a signed APK is an unsigned build plus a signature, and nothing else.

    python3 packaging/same_build.py scorch-1.0.0.apk app/build/outputs/apk/release/app-release-unsigned.apk

APK signature schemes v2 and v3 put the signature in a block between the ZIP entries and the
central directory, padded with zeros to a 4096 byte boundary, and move the central directory
offset accordingly. This script takes that block out and compares every other byte. It only
checks that the contents are identical; `apksigner verify` checks that the signature is valid.
"""
import struct
import sys

MAGIC = b"APK Sig Block 42"


def zip_parts(data):
    eocd = data.rfind(b"PK\x05\x06")
    if eocd < 0:
        sys.exit("not a ZIP file")
    cd = struct.unpack("<I", data[eocd + 16:eocd + 20])[0]
    return eocd, cd


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__.strip().splitlines()[2].strip())
    signed = open(sys.argv[1], "rb").read()
    unsigned = open(sys.argv[2], "rb").read()

    s_eocd, s_cd = zip_parts(signed)
    u_eocd, u_cd = zip_parts(unsigned)
    if signed[s_cd - 16:s_cd] != MAGIC:
        sys.exit("the first APK has no v2/v3 signing block")
    size = struct.unpack("<Q", signed[s_cd - 24:s_cd - 16])[0]
    block = s_cd - size - 8
    if block < u_cd or struct.unpack("<Q", signed[block:block + 8])[0] != size:
        sys.exit("malformed signing block")

    same = (
        signed[:u_cd] == unsigned[:u_cd]                        # every ZIP entry
        and not any(signed[u_cd:block])                         # only zero padding
        and signed[s_cd:s_eocd] == unsigned[u_cd:u_eocd]        # central directory
        and signed[s_eocd:s_eocd + 16] == unsigned[u_eocd:u_eocd + 16]
        and signed[s_eocd + 20:] == unsigned[u_eocd + 20:]      # end record, except the offset
    )
    if same:
        print("SAME BUILD: the signed APK is the unsigned build plus a signature")
    else:
        print("DIFFERENT: the signed APK contains something the unsigned build does not")
        sys.exit(1)


if __name__ == "__main__":
    main()
