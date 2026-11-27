#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 HexRelic
# Builds the unsigned release APK twice, from the committed source (git archive HEAD), in two
# folders with different paths, and checks that both builds are byte for byte identical.
#
#   packaging/reproduce.sh        (from the project root, with ANDROID_HOME set or a local.properties)
#
# Prints the SHA-256 of the unsigned APK: for a release tag it must match the
# scorch-<version>-unsigned.apk line in that release's SHA256SUMS.
set -euo pipefail
cd "$(dirname "$0")/.."
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$sdk" ] && [ -f local.properties ]; then sdk="$(sed -n 's/^sdk\.dir=//p' local.properties)"; fi
[ -n "$sdk" ] && [ -d "$sdk" ] || { echo "Android SDK not found: set ANDROID_HOME or sdk.dir in local.properties" >&2; exit 1; }
[ -z "$(git status --porcelain)" ] || echo "Note: uncommitted changes are not part of this build (it uses HEAD)." >&2

work="$(mktemp -d /tmp/scorch-repro.XXXXXX)"
apks=()
for n in a second-folder-with-a-longer-path; do
    mkdir -p "$work/$n"
    git archive HEAD | tar -x -C "$work/$n"
    printf 'sdk.dir=%s\n' "$sdk" > "$work/$n/local.properties"
    echo "== building in $work/$n"
    (cd "$work/$n" && ./gradlew --no-daemon --no-build-cache --console=plain -q clean assembleRelease)
    apks+=("$work/$n/app/build/outputs/apk/release/app-release-unsigned.apk")
done
sha256sum "${apks[@]}"
if cmp -s "${apks[0]}" "${apks[1]}"; then
    echo "REPRODUCIBLE: both builds are identical"
else
    echo "NOT REPRODUCIBLE: the builds differ (compare them with diffoscope)"
    exit 1
fi
