#!/usr/bin/env bash
# Buduje aplikację SmartPlan AI z Javą w środku (nie trzeba nic instalować, żeby ją uruchomić).
#   macOS  -> target/desktop/SmartPlan AI-<wersja>.dmg
#   Linux  -> target/desktop/SmartPlan AI/  (folder z programem)
# Wymaga JDK 21+ (z narzędziem jpackage). Klucz OpenRouter bierze z OPENROUTER_BUILD_KEY
# albo z pliku .env w głównym folderze repozytorium; wbudowuje go tylko na czas budowania.
set -euo pipefail

BACKEND_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(dirname "$BACKEND_DIR")"
KEY_FILE="$BACKEND_DIR/src/main/resources/desktop-build.properties"
APP_NAME="SmartPlan AI"
APP_VERSION="${APP_VERSION:-1.0.0}"

read_env() {
  [[ -f "$ROOT_DIR/.env" ]] || return 0
  grep -E "^[[:space:]]*$1[[:space:]]*=" "$ROOT_DIR/.env" | tail -n 1 | cut -d '=' -f 2- \
    | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//' -e 's/^"\(.*\)"$/\1/' -e "s/^'\(.*\)'$/\1/" || true
}

cleanup() { rm -f "$KEY_FILE"; }
trap cleanup EXIT

KEY="${OPENROUTER_BUILD_KEY:-$(read_env OPENROUTER_API_KEY)}"
if [[ -n "$KEY" && "$KEY" != "replace_with_your_openrouter_api_key" ]]; then
  printf 'openrouter.key=%s\n' "$KEY" > "$KEY_FILE"
  echo "Klucz OpenRouter zostanie wbudowany w aplikację."
else
  echo "Uwaga: brak klucza OpenRouter — aplikacja poprosi o niego w zakładce Ustawienia."
fi

# JDK, z którego bierzemy java i jpackage
if [[ -z "${JAVA_HOME:-}" && -x /usr/libexec/java_home ]]; then
  JAVA_HOME="$(/usr/libexec/java_home 2>/dev/null || true)"
fi
JPACKAGE="${JAVA_HOME:+$JAVA_HOME/bin/}jpackage"
JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"
if ! command -v "$JPACKAGE" >/dev/null 2>&1; then
  echo "Nie znaleziono jpackage. Zainstaluj JDK 21+ (np. Temurin) i ustaw JAVA_HOME." >&2
  exit 1
fi

cd "$BACKEND_DIR"
echo "Buduję i testuję backend…"
bash ./mvnw -q -B package

rm -rf target/jpackage-input target/desktop
mkdir -p target/jpackage-input
cp target/smartplan.jar target/jpackage-input/

# Moduły Javy potrzebne Springowi, HTTPS do OpenRouter i polskim nazwom dni.
MODULES="java.se,jdk.unsupported,jdk.localedata,jdk.charsets,jdk.zipfs,jdk.management,jdk.naming.dns,jdk.net"
if "$JAVA" --list-modules | grep -q '^jdk.crypto.ec@'; then
  MODULES="$MODULES,jdk.crypto.ec"   # JDK 21: kryptografia EC dla HTTPS
fi

ARGS=(--name "$APP_NAME" --app-version "$APP_VERSION"
      --input target/jpackage-input --main-jar smartplan.jar
      --java-options "-Dspai.desktop-launch=true"
      --add-modules "$MODULES"
      --dest target/desktop)

case "$(uname -s)" in
  Darwin)
    "$JPACKAGE" --type dmg --icon packaging/icon.icns \
      --mac-package-identifier pl.smartplan.ai --mac-package-name "$APP_NAME" "${ARGS[@]}"
    ;;
  *)
    "$JPACKAGE" --type app-image --icon packaging/icon.png "${ARGS[@]}"
    ;;
esac

echo
echo "Gotowe: $BACKEND_DIR/target/desktop"
ls -1 target/desktop
