#!/usr/bin/env bash
# Mints a short-lived HS256 token for local calls, signed with GRIOTE_JWT_SECRET.
# Development only: in production the token comes from Griote Platform or the OIDC provider.
set -euo pipefail

subject="${1:-dev-user}"
secret="${GRIOTE_JWT_SECRET:?Set GRIOTE_JWT_SECRET (same value as the running backend)}"
ttl="${TTL_SECONDS:-3600}"

b64url() { openssl base64 -A | tr '+/' '-_' | tr -d '='; }

now=$(date +%s)
header=$(printf '{"alg":"HS256","typ":"JWT"}' | b64url)
payload=$(printf '{"sub":"%s","iat":%d,"exp":%d}' "$subject" "$now" "$((now + ttl))" | b64url)
signature=$(printf '%s.%s' "$header" "$payload" | openssl dgst -sha256 -hmac "$secret" -binary | b64url)

printf '%s.%s.%s\n' "$header" "$payload" "$signature"
