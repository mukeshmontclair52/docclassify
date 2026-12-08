#!/usr/bin/env bash
# ============================================================
# WebGuard Document Intelligence — Startup Script
# Launches the Laya multilingual sidecar + Spring Boot app
# ============================================================

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SPRINGBOOT_DIR="$SCRIPT_DIR/webguard-springboot"
LAYA_PORT=8001

# ---------------------------------------------------------------------------
# 1. Start Laya Python sidecar (background)
# ---------------------------------------------------------------------------
echo "=============================="
echo " Starting Laya sidecar :$LAYA_PORT"
echo "=============================="

# Check python / pip
if ! command -v python3 &>/dev/null; then
  echo "WARNING: python3 not found — Laya Layer 9 will be skipped."
else
  cd "$SCRIPT_DIR"

  # Install deps if needed
  pip install --quiet fastapi uvicorn transformers torch 2>/dev/null || true

  # Kill any existing sidecar on the port
  lsof -ti tcp:$LAYA_PORT | xargs kill -9 2>/dev/null || true
  sleep 1

  LAYA_PORT=$LAYA_PORT python3 laya_service.py &
  LAYA_PID=$!
  echo "Laya sidecar started (PID=$LAYA_PID)"

  # Wait up to 30s for it to become healthy
  echo -n "Waiting for Laya sidecar..."
  for i in $(seq 1 30); do
    if curl -sf "http://localhost:$LAYA_PORT/health" >/dev/null 2>&1; then
      echo " ready!"
      break
    fi
    sleep 1
    echo -n "."
  done
fi

# ---------------------------------------------------------------------------
# 2. Start Spring Boot app (foreground)
# ---------------------------------------------------------------------------
echo ""
echo "=============================="
echo " Starting Spring Boot app :8080"
echo "=============================="

cd "$SPRINGBOOT_DIR"
./mvnw spring-boot:run

# On exit, kill the sidecar
if [ -n "$LAYA_PID" ]; then
  kill "$LAYA_PID" 2>/dev/null || true
fi
