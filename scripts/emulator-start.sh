#!/bin/bash
set -euo pipefail
PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export ANDROID_HOME="$PROJECT_DIR/.tools/android-sdk"
EMULATOR="$ANDROID_HOME/emulator/emulator"
if [[ ! -x "$EMULATOR" ]]; then
    echo "No se encuentra el emulador en $EMULATOR" >&2
    exit 1
fi
if ! "$EMULATOR" -list-avds | /usr/bin/grep -Fxq Biro_API35; then
    echo "No se encuentra el dispositivo virtual Biro_API35." >&2
    exit 1
fi
AVD_CONFIG="${ANDROID_AVD_HOME:-$HOME/.android/avd}/Biro_API35.avd/config.ini"
if [[ -f "$AVD_CONFIG" ]]; then
    sed -i.bak 's/^hw.keyboard=no$/hw.keyboard=yes/' "$AVD_CONFIG"
fi
echo "Abriendo Pixel 7 con Android 15. Conserva esta terminal abierta."
echo "En otra terminal ejecuta: ./scripts/emulator-run-app.sh"
# No usar -wipe-data: el almacenamiento del dispositivo virtual debe conservarse.
exec "$EMULATOR" -avd Biro_API35 -gpu auto -no-boot-anim "$@"
