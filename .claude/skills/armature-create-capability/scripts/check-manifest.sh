#!/usr/bin/env bash
# Checks a capability folder with the rules Armature applies when it is registered. Needs Java 25, not a running Armature.
#   .claude/skills/armature-create-capability/scripts/check-manifest.sh capabilities/hosting
set -euo pipefail
if [ $# -ne 1 ] || [ ! -f "$1/manifest.json" ]; then
  echo "usage: $0 <folder with a manifest.json>" >&2
  exit 2
fi
folder="$(cd "$1" && pwd)"
cd "$(dirname "${BASH_SOURCE[0]}")/../../../../backend"
CAPABILITY_FOLDER="$folder" ./mvnw -q test -Dtest=CapabilityFoldersTest
echo "$folder: no problems"
