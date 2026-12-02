#!/bin/bash
set -euo pipefail
PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_DIR"
ADB="$PROJECT_DIR/.tools/android-sdk/platform-tools/adb"
if [[ ! -x "$ADB" ]]; then
    echo "No se encuentra adb en $ADB" >&2
    exit 1
fi
"$ADB" start-server
find_device() {
    local serial device_state remainder name
    while read -r serial device_state remainder; do
        if [[ "$serial" == emulator-* && "$device_state" == device ]]; then
            name="$("$ADB" -s "$serial" emu avd name 2>/dev/null | tr -d '\r' | head -n 1)"
            if [[ "$name" == Biro_API35 ]]; then
                printf '%s' "$serial"
                return 0
            fi
        fi
    done < <("$ADB" devices)
    return 1
}
echo "Esperando al emulador Biro_API35 (hasta 120 segundos)…"
DEVICE_SERIAL=""
for ((attempt=0; attempt<60; attempt++)); do
    DEVICE_SERIAL="$(find_device || true)"
    if [[ -n "$DEVICE_SERIAL" ]] && [[ "$("$ADB" -s "$DEVICE_SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; then
        break
    fi
    DEVICE_SERIAL=""
    sleep 2
done
if [[ -z "$DEVICE_SERIAL" ]]; then
    echo "Arranca primero ./scripts/emulator-start.sh y vuelve a intentarlo." >&2
    exit 1
fi
"$ADB" -s "$DEVICE_SERIAL" shell settings put secure show_ime_with_hard_keyboard 1
./gradlew spotlessApply
./gradlew :app:assembleDebug
# -r actualiza la instalación sin borrar la base de datos ni las preferencias.
"$ADB" -s "$DEVICE_SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk
"$ADB" -s "$DEVICE_SERIAL" shell am start -n es.biro/.MainActivity
echo "Biro está abierta. La instalación conserva los datos existentes del emulador."
