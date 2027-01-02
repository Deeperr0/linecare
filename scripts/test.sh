#!/usr/bin/env bash
# Runs every test. GitHub runs exactly the same script.
set -euo pipefail
cd "$(dirname "$0")/.."
(cd frontend && npm test && npm run build:local)
cd emulators
exec npm run exec -- "cd ../backend && ./mvnw -B clean package && cd ../frontend && npm run test:e2e"
