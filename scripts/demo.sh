#!/usr/bin/env bash
set -euo pipefail

BASE_URL="http://localhost:8080"

step() {
  echo
  echo "=== $1 ==="
}

set_mode() {
  curl -s -X POST "$BASE_URL/external/mode" -H "Content-Type: application/json" -d "{\"mode\": \"$1\"}" > /dev/null
}

charge() {
  curl -s "$BASE_URL/payments/charge"
  echo
}

circuit_state() {
  curl -s "$BASE_URL/payments/circuit-state"
  echo
}

step "1) External service healthy (mode=OK) -> circuit stays CLOSED"
set_mode OK
for i in 1 2 3; do charge; done
circuit_state

step "2) External service failing (mode=FAILING) -> consecutive failures trip the breaker"
set_mode FAILING
for i in 1 2 3 4 5 6; do charge; done
circuit_state

step "3) Circuit OPEN: calls fail fast via fallback, WITHOUT reaching the external service"
set_mode OK
for i in 1 2; do charge; done
circuit_state

step "4) Waiting waitDurationInOpenState (10s) for the breaker to allow a trial call..."
sleep 11

step "5) HALF_OPEN: trial calls succeed (external service already back to OK) -> circuit closes"
for i in 1 2 3; do charge; done
circuit_state

echo
echo "Full circuit breaker cycle demonstrated: CLOSED -> OPEN -> HALF_OPEN -> CLOSED."
