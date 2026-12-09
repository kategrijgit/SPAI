#!/usr/bin/env bash
# Uruchamia backend na macOS / Linux.
#   ./run-local.sh             — lokalna baza H2 (backend/data/)
#   ./run-local.sh --postgres  — PostgreSQL z docker compose (wymaga DB_PASSWORD w .env)
set -euo pipefail

BACKEND_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT_DIR="$(dirname "$BACKEND_DIR")"
DOTENV="$ROOT_DIR/.env"
SECRETS_DIR="$BACKEND_DIR/.local-secrets"
PROFILE="local"

if [[ "${1:-}" == "--postgres" ]]; then
  PROFILE="postgres"
fi

read_env() {
  [[ -f "$DOTENV" ]] || return 0
  grep -E "^[[:space:]]*$1[[:space:]]*=" "$DOTENV" | tail -n 1 | cut -d '=' -f 2- \
    | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//' -e 's/^"\(.*\)"$/\1/' -e "s/^'\(.*\)'$/\1/" || true
}

# Sekret JWT: generowany raz i przechowywany lokalnie (poza Gitem).
mkdir -p "$SECRETS_DIR"
chmod 700 "$SECRETS_DIR"
if [[ ! -s "$SECRETS_DIR/jwt-secret" ]]; then
  head -c 32 /dev/urandom | base64 > "$SECRETS_DIR/jwt-secret"
  chmod 600 "$SECRETS_DIR/jwt-secret"
fi
export JWT_SECRET="$(tr -d '\n' < "$SECRETS_DIR/jwt-secret")"

OPENROUTER_KEY="$(read_env OPENROUTER_API_KEY)"
if [[ -n "$OPENROUTER_KEY" && "$OPENROUTER_KEY" != "replace_with_your_openrouter_api_key" ]]; then
  export OPENROUTER_API_KEY="$OPENROUTER_KEY"
else
  echo "Uwaga: brak OPENROUTER_API_KEY w .env — generator AI nie będzie działał."
fi

if [[ "$PROFILE" == "postgres" ]]; then
  DB_PASS="$(read_env DB_PASSWORD)"
  if [[ -z "$DB_PASS" || "$DB_PASS" == "change_me" ]]; then
    echo "Ustaw DB_PASSWORD w pliku .env i uruchom bazę: docker compose up -d" >&2
    exit 1
  fi
  export DB_PASSWORD="$DB_PASS"
fi

echo "Uruchamiam backend (profil: $PROFILE) na http://127.0.0.1:8080. Zatrzymanie: Ctrl+C."
cd "$BACKEND_DIR"
exec ./mvnw -q spring-boot:run -Dspring-boot.run.profiles="$PROFILE"
