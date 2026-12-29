#!/usr/bin/env bash
# Prepares the dev Garage once: layout of the single node, the bucket of the works, and a dev
# key with the values of .env.example. Safe to run again.
set -euo pipefail
cd "$(dirname "$0")/.."
garage() { docker compose -f docker-compose.dev.yml exec -T garage /garage "$@"; }

BUCKET=${GRIOTE_STORAGE_BUCKET:-griote-ai-works}
KEY_ID=${GRIOTE_STORAGE_ACCESS_KEY:-GK0123456789abcdef01234567}
KEY_SECRET=${GRIOTE_STORAGE_SECRET_KEY:-0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef}

node=$(garage status 2>/dev/null | awk '/^[0-9a-f]{16}/ {print $1; exit}')
if garage layout show 2>/dev/null | grep -q "No nodes currently have a role"; then
  garage layout assign -z dev -c 1G "$node"
  garage layout apply --version 1
fi
garage key info "$KEY_ID" >/dev/null 2>&1 || garage key import --yes -n griote-ai-dev "$KEY_ID" "$KEY_SECRET"
garage bucket info "$BUCKET" >/dev/null 2>&1 || garage bucket create "$BUCKET"
garage bucket allow --read --write --owner "$BUCKET" --key "$KEY_ID"
echo "Garage ready: bucket $BUCKET on http://localhost:3900"
