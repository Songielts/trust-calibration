#!/usr/bin/env bash
# Runs on the cloud server: update to the latest main and restart the containers.
# Called by the CD job in .github/workflows/ci.yml over SSH (the deploy key on the
# server may run only this script), or by hand:  bash scripts/deploy.sh
set -euo pipefail

cd "$(dirname "$0")/.."
COMPOSE="docker compose -f docker-compose.yml -f docker-compose.prod.yml"

echo "== Updating code"
git fetch --quiet origin main
git reset --hard origin/main      # the server has no local changes; .env is untracked and kept
git log --oneline -1

echo "== Rebuilding and restarting"
$COMPOSE up -d --build --remove-orphans

echo "== Removing old images"
docker image prune -f > /dev/null

$COMPOSE ps
