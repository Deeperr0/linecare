#!/usr/bin/env bash
# Starts only the backend, connected to emulators that are already running.
set -euo pipefail
cd "$(dirname "$0")/../backend"
export FIRESTORE_EMULATOR_HOST=127.0.0.1:8085
exec ./mvnw -q -B spring-boot:test-run -Dspring-boot.run.main-class=com.linecare.local.LocalApplication
