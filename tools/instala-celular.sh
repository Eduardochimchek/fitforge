#!/bin/bash
# Uso: tools/instala-celular.sh [--so-backup]
# Copia o banco do FitForge do celular para ~/Eduardo/backups/fitforge/<data-hora>/ e, se der certo, instala o APK debug.
set -euo pipefail
PKG=app.fitforge
DEST_BASE="${FITFORGE_BACKUPS:-$HOME/Eduardo/backups/fitforge}"
APK="$(cd "$(dirname "$0")/.." && pwd)/app/build/outputs/apk/debug/app-debug.apk"

SERIAL=$(adb devices | awk 'NR>1 && $2=="device" && $1 !~ /^emulator-/ {print $1; exit}')
[ -z "$SERIAL" ] && { echo "Nenhum celular conectado (só emulador ou nada)."; exit 1; }
A="adb -s $SERIAL"

DEST="$DEST_BASE/$(date +%Y%m%d-%H%M%S)"
mkdir -p "$DEST"
if $A shell pm path $PKG >/dev/null 2>&1; then
  [ "${1:-}" = "--so-backup" ] || $A shell am force-stop $PKG
  for f in fitforge.db fitforge.db-wal fitforge.db-shm; do
    if $A shell run-as $PKG ls databases/$f >/dev/null 2>&1; then
      $A exec-out run-as $PKG cat databases/$f > "$DEST/$f"
    fi
  done
  python3 - "$DEST/fitforge.db" <<'PY'
import sqlite3, sys
c = sqlite3.connect(sys.argv[1])
ok = c.execute("PRAGMA integrity_check").fetchone()[0]
v = c.execute("PRAGMA user_version").fetchone()[0]
def n(t):
    try: return c.execute(f"select count(*) from {t}").fetchone()[0]
    except Exception: return "-"
print(f"backup: integridade={ok} schema=v{v} sessoes={n('sessions')} series={n('set_logs')} treinos={n('workouts')} peso={n('body_entries')} favoritos={c.execute('select count(*) from exercises where favorite=1').fetchone()[0]}")
sys.exit(0 if ok == "ok" else 1)
PY
  echo "backup em: $DEST"
else
  echo "FitForge não está instalado no celular; nada para copiar."
fi
[ "${1:-}" = "--so-backup" ] && exit 0
[ -f "$APK" ] || { echo "APK não encontrado: rode ./gradlew assembleDebug"; exit 1; }
$A install -r "$APK"
echo "instalado: $($A shell dumpsys package $PKG | grep -m1 versionName | tr -d ' ')"
