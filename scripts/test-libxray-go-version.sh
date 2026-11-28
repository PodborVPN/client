#!/bin/sh
set -eu

root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
. "$root/libxray.version"
actual=$("$root/scripts/libxray-go-version.sh" "$LIBXRAY_VERSION")
[ "$actual" = "v1.261109.0" ]
[ "$("$root/scripts/libxray-go-version.sh" v26.1.9)" = "v1.260109.0" ]

for version in v26.11 v26.13.9 v26.11.32; do
  if "$root/scripts/libxray-go-version.sh" "$version" >/dev/null 2>&1; then
    echo "некорректная версия принята: $version" >&2
    exit 1
  fi
done
