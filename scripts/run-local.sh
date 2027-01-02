#!/usr/bin/env bash
# Starts the whole app on this laptop with invented data: http://127.0.0.1:8080
# Nothing touches Google Cloud. Ctrl+C stops everything, and the data is gone.
set -euo pipefail
cd "$(dirname "$0")/.."
(cd frontend && npm run build:local)
cd emulators
exec npm run exec -- "node ../scripts/demo-data.mjs --local && ../scripts/backend-local.sh"
