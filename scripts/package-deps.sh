#!/usr/bin/env bash
# Renders a package-level dependency graph of the app packages.
set -euo pipefail

REPO_ROOT=$(cd "$(dirname "$0")/.." && pwd)
OUT_DIR="$REPO_ROOT/build/deps"
CLASSES_DIR="$REPO_ROOT/build/classes/java/main"

cd "$REPO_ROOT"
./gradlew classes --console=plain -q

rm -rf "$OUT_DIR"
jdeps -verbose:package --dot-output "$OUT_DIR" "$CLASSES_DIR"

# jdeps (JDK 25) writes all edges to main.dot; keep only lettre-to-lettre edges.
{
  cat <<'EOF'
digraph packages {
  node [shape=box];
  "lettre"       [label=<<B>lettre</B><BR/>App wiring>];
  "lettre.cli"   [label=<<B>lettre.cli</B><BR/>picocli commands>];
  "lettre.dump"  [label=<<B>lettre.dump</B><BR/>mail content dump>];
  "lettre.gmail" [label=<<B>lettre.gmail</B><BR/>gmail client>];
EOF
  grep -E '"lettre[^"]*"\s*-> "lettre' "$OUT_DIR/main.dot" \
    | sed -E 's/^\s+"([^"]+)"\s*-> "([^"]+) \(main\)";\s*$/  "\1" -> "\2";/'
  echo '}'
} > "$OUT_DIR/packages.dot"

mkdir -p "$REPO_ROOT/doc"
dot -Tsvg "$OUT_DIR/packages.dot" -o "$REPO_ROOT/doc/packages.svg"
echo "Wrote $REPO_ROOT/doc/packages.svg (raw edges incl. JDK/third-party: $OUT_DIR/main.dot)"
