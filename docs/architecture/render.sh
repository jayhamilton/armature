#!/usr/bin/env bash
# Draws every docs/**/*.puml as an .svg next to it. Run after editing a diagram and commit both.
# Needs Node only. Usage: docs/architecture/render.sh
set -euo pipefail
node "$(dirname "${BASH_SOURCE[0]}")/draw/draw.mjs"
