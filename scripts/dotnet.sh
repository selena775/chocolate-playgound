#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export DOTNET_CLI_TELEMETRY_OPTOUT=1
if [ -x "$ROOT/.tools/dotnet/dotnet" ]; then
  export DOTNET_ROOT="$ROOT/.tools/dotnet"
  exec "$DOTNET_ROOT/dotnet" "$@"
fi
if command -v dotnet >/dev/null 2>&1; then
  exec dotnet "$@"
fi
echo "Install the .NET 10 SDK: https://dotnet.microsoft.com/download/dotnet/10.0" >&2
exit 1
