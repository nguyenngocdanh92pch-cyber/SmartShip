#!/usr/bin/env bash
# ==============================================================================
# SmartShip Backend — One-Command Database Seeder (Linux / macOS / Git Bash)
# Usage: ./data-seed/run-seed.sh
# ==============================================================================
set -euo pipefail

SEED_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(dirname "$SEED_DIR")"

POSTGRES_USER="smartship"
GATEWAY_PORT="8080"
if [[ -f "$ROOT_DIR/.env" ]]; then
  val=$(grep -E '^POSTGRES_USER=' "$ROOT_DIR/.env" | tail -n1 | cut -d'=' -f2- | tr -d '\r')
  [[ -n "$val" ]] && POSTGRES_USER="$val"
  val=$(grep -E '^GATEWAY_PORT=' "$ROOT_DIR/.env" | tail -n1 | cut -d'=' -f2- | tr -d '\r')
  [[ -n "$val" ]] && GATEWAY_PORT="$val"
fi

echo "=== SmartShip Data Seeder ==="

if [[ "$(docker inspect -f '{{.State.Running}}' smartship-postgres-core 2>/dev/null || true)" != "true" ]]; then
  echo "ERROR: Container 'smartship-postgres-core' is not running. Run 'docker compose up -d' first!" >&2
  exit 1
fi

wait_table_ready() {
  local db="$1"
  local table="$2"
  local container="$3"
  for i in $(seq 1 30); do
    exists=$(docker exec smartship-postgres-core psql -U "$POSTGRES_USER" -d "$db" -tAc "SELECT to_regclass('public.$table');" 2>/dev/null | tr -d '[:space:]' || true)
    if [[ "$exists" == "$table" ]]; then
      return 0
    fi
    [[ "$i" -eq 1 ]] && echo "  ... Waiting for $container to finish initializing [$db.$table]..."
    sleep 2
  done
  echo "ERROR: Table '$table' in '$db' was not created after 60s. Recent logs of $container:" >&2
  docker logs --tail 30 "$container" >&2 || true
  exit 1
}

wait_table_ready "user_db"                 "users"             "smartship-auth-service"
wait_table_ready "user_profiles_db"        "user_profiles"     "smartship-user-service"
wait_table_ready "shipment_service_db"     "system_settings"   "smartship-shipment-service"
wait_table_ready "notification_service_db" "notification_logs" "smartship-notification-service"

seed_pg() {
  local db="$1"
  local file="$2"
  echo "  -> Seeding PostgreSQL [$db] from $(basename "$file")..."
  docker exec -i smartship-postgres-core psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$db" < "$file" >/dev/null
}

seed_pg "user_db"                 "$SEED_DIR/01-auth-seed.sql"
seed_pg "user_profiles_db"        "$SEED_DIR/02-user-seed.sql"
seed_pg "shipment_service_db"     "$SEED_DIR/03-shipment-seed.sql"
seed_pg "notification_service_db" "$SEED_DIR/04-notification-seed.sql"

echo "  -> Seeding MongoDB [smartship_location] from 05-location-seed.js..."
docker exec -i smartship-mongodb sh -c 'mongosh --quiet -u "$MONGO_INITDB_ROOT_USERNAME" -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin' < "$SEED_DIR/05-location-seed.js" >/dev/null

echo "  -> Seeding Chatbot RAG knowledge via API Gateway (http://localhost:${GATEWAY_PORT})..."
if command -v curl >/dev/null 2>&1 && command -v jq >/dev/null 2>&1; then
  TOKEN=$(curl -fsS -X POST "http://localhost:${GATEWAY_PORT}/auth/login" \
    -H "Content-Type: application/json" \
    -d '{"phoneNumber":"0901000001","password":"SmartShip@123"}' | jq -r '.token // empty' || true)
  if [[ -n "$TOKEN" ]]; then
    EXISTING=$(curl -fsS "http://localhost:${GATEWAY_PORT}/chatbot/knowledge" -H "Authorization: Bearer $TOKEN" || echo "[]")
    jq -c '.[]' "$SEED_DIR/06-chatbot-knowledge.json" | while read -r rule; do
      TITLE=$(echo "$rule" | jq -r '.title')
      if ! echo "$EXISTING" | jq -e --arg t "$TITLE" 'any(.[]; .title == $t)' >/dev/null 2>&1; then
        curl -fsS -X POST "http://localhost:${GATEWAY_PORT}/chatbot/knowledge" \
          -H "Authorization: Bearer $TOKEN" \
          -H "Content-Type: application/json" \
          -d "$rule" >/dev/null
      fi
    done
    echo "     Chatbot knowledge synced into pgvector."
  else
    echo "  [WARN] Could not authenticate at API Gateway; re-run script once services are ready."
  fi
else
  echo "  [INFO] Install curl + jq to auto-seed Chatbot RAG via API Gateway, or add rules via Swagger UI."
fi

echo ""
echo "=== SEED COMPLETED SUCCESSFULLY ==="
echo "Swagger UI: http://localhost:${GATEWAY_PORT}/swagger-ui.html"
echo "Demo Accounts (Password for all: SmartShip@123):"
echo "  - ADMIN  (ACTIVE)  : 0901000001"
echo "  - SENDER (DIAMOND) : 0902000001"
echo "  - SENDER (SILVER)  : 0902000002"
echo "  - DRIVER (ACTIVE)  : 0903000001"
echo "  - DRIVER (PENDING) : 0903000002"
echo "  - DRIVER (LOCKED)  : 0903000003"
