# scripts

- `package-deps.sh` — renders the package dependency graph of the app packages.

## package-deps.sh

Usage (from anywhere):

    scripts/package-deps.sh

Requires on PATH: JDK (jdeps), Graphviz (dot). Compiles the app, runs jdeps,
and writes:

- `doc/packages.svg` — app packages only (`lettre*`), box per package,
  arrow A -> B means A depends on B. Checked into the repo.
- `build/deps/main.dot` — raw jdeps output, includes JDK and third-party
  packages (third-party shows as "not found"; pass `--class-path` to jdeps to
  resolve them).
