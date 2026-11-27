#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 HexRelic
# Builds a Scorch release from a clean, committed checkout into ../dist/<version>/:
#   scorch-<version>.apk            signed release APK (upload this)
#   scorch-<version>-unsigned.apk   the same build before signing (kept for comparison)
#   SHA256SUMS                      hashes of both (upload this)
#
# The release build is unsigned and reproducible (docs/REPRODUCIBLE.md). This script signs a
# copy with apksigner, using storeFile and keyAlias from keystore.properties (see
# CONTRIBUTING.md), and keeps the alignment so the signed APK is the unsigned one plus a
# signature (packaging/same_build.py checks that). apksigner asks for the keystore password
# itself; it is never stored.
# Without keystore.properties only the unsigned APK is written, to ../dist/<version>-unsigned/.
set -euo pipefail
cd "$(dirname "$0")/.."

# SHA-256 of the official signing certificate (CN=HexRelic).
official_cert="607117b135d6e41f27c0f93a6497be6885a1074798d9ec2d5d5fad1872437f28"

if [ -n "$(git status --porcelain)" ]; then
    echo "The working tree has uncommitted changes; commit first so the APK matches the source." >&2
    exit 1
fi

sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$sdk" ] && [ -f local.properties ]; then sdk="$(sed -n 's/^sdk\.dir=//p' local.properties)"; fi
bt="$sdk/build-tools/36.0.0"
[ -x "$bt/apksigner" ] && [ -x "$bt/zipalign" ] || { echo "build-tools 36.0.0 not found in $sdk (set ANDROID_HOME)" >&2; exit 1; }

version="$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)"
[ -n "$version" ] || { echo "versionName not found in app/build.gradle.kts" >&2; exit 1; }
prop() { sed -n "s/^$1=//p" keystore.properties; }
if [ -f keystore.properties ]; then
    ks="$(prop storeFile)"; alias="$(prop keyAlias)"
    [ -f "$ks" ] && [ -n "$alias" ] || { echo "keystore.properties needs storeFile (an existing file) and keyAlias" >&2; exit 1; }
    out="../dist/$version"
else
    out="../dist/$version-unsigned"
fi
if [ -e "$out" ]; then
    echo "$out already exists; remove it or bump the version." >&2
    exit 1
fi

echo "== 1/4 tests and a clean release build of $version"
./gradlew --no-daemon --no-build-cache --console=plain clean testDebugUnitTest assembleRelease
unsigned="app/build/outputs/apk/release/app-release-unsigned.apk"
"$bt/zipalign" -c -P 16 4 "$unsigned"

mkdir -p "$out"
cp "$unsigned" "$out/scorch-$version-unsigned.apk"

if [ -f keystore.properties ]; then
    echo "== 2/4 signing a copy (APK signature schemes v2 and v3)"
    # v1 (JAR) signatures are only read by Android 6 and older; Scorch needs Android 8.
    "$bt/apksigner" sign --ks "$ks" --ks-key-alias "$alias" \
        --alignment-preserved true --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false \
        --out "$out/scorch-$version.apk" "$unsigned"

    echo "== 3/4 verifying"
    certs="$("$bt/apksigner" verify --verbose --print-certs --min-sdk-version 26 "$out/scorch-$version.apk")"
    echo "$certs" | grep -E "Verified using v[23]|certificate DN|certificate SHA-256"
    cert="$(echo "$certs" | sed -n 's/^Signer #1 certificate SHA-256 digest: //p')"
    python3 packaging/same_build.py "$out/scorch-$version.apk" "$out/scorch-$version-unsigned.apk"
    if [ "$cert" != "$official_cert" ]; then
        echo "WARNING: signed with $cert, not the official certificate. Don't publish this." >&2
    fi
else
    echo "== 2/4, 3/4 skipped: no keystore.properties, so nothing is signed"
fi

echo "== 4/4 checksums"
(cd "$out" && sha256sum scorch-*.apk > SHA256SUMS && cat SHA256SUMS)
echo
echo "Built $out"
