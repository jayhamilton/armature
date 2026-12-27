#!/usr/bin/env bash
# Starts the sample MCP server (or a copy of its folder) and says how to register it with a local Armature.
#   .claude/skills/armature-create-capability/scripts/run-local.sh [folder]
set -euo pipefail
folder="${1:-$(dirname "${BASH_SOURCE[0]}")/../assets/mcp-server}"
cd "$folder"
[ -d node_modules ] || npm install --no-fund --no-audit
cat <<TEXT
1. Start the backend so that it may reach this server:
     cd backend && ARMATURE_DATASOURCE_ALLOWED_HOSTS=127.0.0.1 ./mvnw spring-boot:run
2. Sign in as erin@example.com, open Capabilities, and register:
$(sed 's/^/     /' manifest.json)
3. Ask the assistant for the office temperatures.

TEXT
exec npm start --silent
