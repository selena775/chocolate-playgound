#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
destination="$ROOT/android/app/src/main/graphql/schema.graphqls"
temporary="$(mktemp "$destination.XXXXXX")"
trap 'rm -f "$temporary"' EXIT
curl --fail --silent --show-error "http://localhost:5000/graphql?sdl" -o "$temporary"
if ! grep -q 'type Query' "$temporary"; then
  echo "The BFF did not return a GraphQL schema. Existing schema was not changed." >&2
  exit 1
fi
mv "$temporary" "$destination"
echo "Exported the BFF schema to $destination"
