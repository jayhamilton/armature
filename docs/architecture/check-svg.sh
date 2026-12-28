#!/usr/bin/env bash
# Fails when a source is not valid PlantUML, a committed SVG is stale, missing, orphaned, or shown on no page, or a module
# diagram has no canvas beside it (ADR-0013). The drawings do not depend on the machine's fonts, so they are compared byte for byte.
# Usage: docs/architecture/check-svg.sh
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/plantuml.sh"

failures=0
node "$REPO_ROOT/docs/architecture/draw/draw.mjs" --check || failures=1

fetch_plantuml
sources=()
while IFS= read -r f; do sources+=("$f"); done < <(list_puml_sources)
(cd "$REPO_ROOT" && check_plantuml "${sources[@]}") || failures=$((failures + 1))

# A drawing whose source is gone is an orphan.
while IFS= read -r svg; do
  if grep -q '<!-- Drawn from ' "$REPO_ROOT/$svg" && [[ ! -f "$REPO_ROOT/${svg%.svg}.puml" ]]; then
    echo "ORPHAN   $svg (no matching .puml)"
    failures=$((failures + 1))
  fi
done < <(cd "$REPO_ROOT" && find docs -name '*.svg' -not -path '*/node_modules/*' -not -path 'docs/site/build/*' | sort)

# A picture nobody sees explains nothing: every diagram is embedded in at least one page.
while IFS= read -r svg; do
  if ! grep -rqE --include='*.md' --include='*.mdx' "!\\[[^]]*\\]\\(([^)]*/)?$(basename "$svg")\\)" "$REPO_ROOT/docs" --exclude-dir=node_modules; then
    echo "UNSHOWN  $svg (embed it in a page: ![what it shows]($(basename "$svg")))"
    failures=$((failures + 1))
  fi
done < <(cd "$REPO_ROOT" && find docs/architecture docs/patterns -name '*.svg' | sort)

# ModuleDocumentationTest writes each module's diagram and its canvas together, so commit both.
while IFS= read -r puml; do
  if [[ ! -f "$REPO_ROOT/${puml%.puml}.adoc" ]]; then
    echo "NOCANVAS $puml (commit the module-<name>.adoc that ModuleDocumentationTest writes beside it)"
    failures=$((failures + 1))
  fi
done < <(cd "$REPO_ROOT" && find docs/architecture/modules -name 'module-*.puml' | sort)

if (( failures > 0 )); then
  echo "$failures diagram problem(s)"
  exit 1
fi
echo "All ${#sources[@]} diagram(s) up to date"
