#!/usr/bin/env bash
set -euo pipefail

cd /app

SERVICE_MODULE="${SERVICE_MODULE:-product-service}"
LOCK_FILE="/root/.m2/.quickkart-mvn.lock"

mkdir -p /root/.m2

run_locked_mvn() {
    (
        flock 200
        mvn "$@"
    ) 200>"$LOCK_FILE"
}

echo "[dev:${SERVICE_MODULE}] Installing parent and common-module..."
run_locked_mvn -B -pl common-module -am install -DskipTests

echo "[dev:${SERVICE_MODULE}] Compiling ${SERVICE_MODULE}..."
run_locked_mvn -B -pl "${SERVICE_MODULE}" test-compile

fingerprint() {
    local dir="$1"
    if [ -d "$dir" ]; then
        find "$dir" -type f -printf '%T@ %p\n' 2>/dev/null | sort | sha256sum | awk '{print $1}'
    fi
}

last_common=$(fingerprint "/app/common-module/src")
last_service=$(fingerprint "/app/${SERVICE_MODULE}/src")

(
    while true; do
        sleep 1
        curr_common=$(fingerprint "/app/common-module/src")
        curr_service=$(fingerprint "/app/${SERVICE_MODULE}/src")

        if [ "$curr_common" != "$last_common" ]; then
            echo "[dev:${SERVICE_MODULE}] Change detected in common-module/src -> compiling..."
            if run_locked_mvn -B -o -pl "${SERVICE_MODULE}" -am compile; then
                echo "[dev:${SERVICE_MODULE}] Compile succeeded. DevTools will reload shortly."
            else
                echo "[dev:${SERVICE_MODULE}] Compile failed. Fix the error and save again."
            fi
            last_common="$curr_common"
            last_service="$curr_service"
        elif [ "$curr_service" != "$last_service" ]; then
            echo "[dev:${SERVICE_MODULE}] Change detected in ${SERVICE_MODULE}/src -> compiling..."
            if run_locked_mvn -B -o -pl "${SERVICE_MODULE}" compile; then
                echo "[dev:${SERVICE_MODULE}] Compile succeeded. DevTools will reload shortly."
            else
                echo "[dev:${SERVICE_MODULE}] Compile failed. Fix the error and save again."
            fi
            last_service="$curr_service"
        fi
    done
) &
WATCHER_PID=$!

echo "[dev:${SERVICE_MODULE}] Starting Spring Boot with DevTools..."
mvn -B -pl "${SERVICE_MODULE}" spring-boot:run &
APP_PID=$!

cleanup() {
    kill "$WATCHER_PID" "$APP_PID" 2>/dev/null || true
    wait "$APP_PID" 2>/dev/null || true
}
trap cleanup INT TERM EXIT

wait "$APP_PID"
