#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
./scripts/dotnet.sh build ChocolatePlayground.slnx --nologo --verbosity quiet
catalog_pid=""
bff_pid=""
cleanup() {
  trap - EXIT INT TERM
  if [ -n "$bff_pid" ]; then kill "$bff_pid" 2>/dev/null || true; fi
  if [ -n "$catalog_pid" ]; then kill "$catalog_pid" 2>/dev/null || true; fi
  wait 2>/dev/null || true
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
(cd backend/Catalog.Api && exec "$ROOT/scripts/dotnet.sh" bin/Debug/net10.0/Catalog.Api.dll) &
catalog_pid=$!
(cd backend/Chocolate.Bff && exec "$ROOT/scripts/dotnet.sh" bin/Debug/net10.0/Chocolate.Bff.dll) &
bff_pid=$!
echo "Catalogue: http://localhost:5001/api/chocolates"
echo "GraphQL IDE: http://localhost:5000/graphql"
echo "Press Ctrl+C to stop both servers."
while kill -0 "$catalog_pid" 2>/dev/null && kill -0 "$bff_pid" 2>/dev/null; do sleep 1; done
echo "A backend process stopped. See the output above for details." >&2
exit 1
