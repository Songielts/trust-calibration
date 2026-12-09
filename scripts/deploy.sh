#!/usr/bin/env bash
# Runs on the cloud server: update to the latest main and restart the containers.
# Called by the CD job in .github/workflows/ci.yml over SSH (the deploy key on the
# server may run only this script), or by hand:  bash scripts/deploy.sh
set -euo pipefail

# Everything is inside main(), so bash reads the whole file before running it:
# the git reset below may replace this very file while it is running.
main() {
    cd "$(dirname "$0")/.."
    local compose="docker compose -f docker-compose.yml -f docker-compose.prod.yml"

    echo "== Updating code"
    git fetch --quiet origin main
    git reset --hard origin/main      # the server has no local changes; .env is untracked and kept
    git log --oneline -1

    echo "== Rebuilding"
    $compose build

    echo "== Restarting"
    $compose up -d mysql                                   # the database keeps running if unchanged
    $compose up -d --force-recreate backend frontend       # always start the new images

    echo "== Removing old images"
    docker image prune -f > /dev/null

    $compose ps
}

main "$@"
exit
