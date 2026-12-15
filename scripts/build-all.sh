#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

echo "Running :core unit tests..."
./gradlew :core:test --no-daemon

if [ "$#" -gt 0 ]; then
  VERSIONS=("$@")
else
  mapfile -t VERSIONS < <(ls versions/*.properties | xargs -n1 basename | sed 's/\.properties$//' | sort -V)
fi

for v in "${VERSIONS[@]}"; do
  echo "Building FriendShield for Minecraft ${v}..."
  ./gradlew :mod:build --no-daemon "-PtargetMc=${v}"
done

echo "All requested builds completed cleanly into releases/."
