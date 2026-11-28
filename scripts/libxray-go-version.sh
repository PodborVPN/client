#!/bin/sh
set -eu

version=${1:?Укажи CalVer-версию libXray}

printf '%s\n' "$version" | awk -F '[v.]' '
  NF != 4 || $1 != "" || length($2) != 2 || $2 !~ /^[0-9]+$/ ||
  length($3) < 1 || length($3) > 2 || $3 !~ /^[0-9]+$/ ||
  length($4) < 1 || length($4) > 2 || $4 !~ /^[0-9]+$/ ||
  $3 < 1 || $3 > 12 || $4 < 1 || $4 > 31 { exit 1 }
  { printf "v1.%02d%02d%02d.0\n", $2, $3, $4 }
'
