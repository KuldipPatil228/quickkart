#!/usr/bin/env bash
set -euo pipefail

cd /app

echo "[dev] Installing parent & common-module into local Maven repo..."
mvn -B -pl common-module -am install -DskipTests

echo "[dev] Compiling product-service..."
mvn -B -pl product-service test-compile

# Compute a fast modification-time fingerprint for mounted Windows/macOS/Linux volumes.
fingerprint() {
    local dir="$1"
    if [ -d "$dir" ]; then
        find "$dir" -type f -printf '%T@ %p\n' 2>/dev/null | sort | sha256sum | awk '{print $1}'
    fi
}

last_common=$(fingerprint "/app/common-module/src")
last_product=$(fingerprint "/app/product-service/src")

# Poll mounted source trees instead of relying on inotify (which misses Windows host edits).
(
    while true; do
        sleep 1
        curr_common=$(fingerprint "/app/common-module/src")
        curr_product=$(fingerprint "/app/product-service/src")

        if [ "$curr_common" != "$last_common" ]; then
            echo "[dev] Change detected in common-module/src -> compiling common-module and product-service..."
            if mvn -B -o -pl product-service -am compile; then
                echo "[dev] Compile succeeded. DevTools will reload shortly."
            else
                echo "[dev] Compile failed. Fix the error and save again."
            fi
            last_common="$curr_common"
            last_product="$curr_product"
        elif [ "$curr_product" != "$last_product" ]; then
            echo "[dev] Change detected in product-service/src -> compiling product-service..."
            if mvn -B -o -pl product-service compile; then
                echo "[dev] Compile succeeded. DevTools will reload shortly."
            else
                echo "[dev] Compile failed. Fix the error and save again."
            fi
            last_product="$curr_product"
        fi
    done
) &
WATCHER_PID=$!

echo "[dev] Starting product-service with Spring Boot DevTools..."
mvn -B -pl product-service spring-boot:run &
APP_PID=$!

cleanup() {
    kill "$WATCHER_PID" "$APP_PID" 2>/dev/null || true
    wait "$APP_PID" 2>/dev/null || true
}
trap cleanup INT TERM EXIT

wait "$APP_PID"
