#!/usr/bin/env bash
# Сборка LibXray.xcframework (iOS: устройство + симулятор) из того же тега XTLS/libXray, что и Android-сборка.
#   build-libxray.sh        — собрать, если Frameworks/LibXray.xcframework ещё нет
#   build-libxray.sh force  — пересобрать
# Только macOS (gomobile под Apple требует Xcode). Цели и минимальная iOS — как build/app/apple_gomobile.py апстрима,
# флаги линковки — как у Android (-checklinkname=0 не убирать).
set -euo pipefail
cd "$(dirname "$0")/.."

source ../libxray.version
TAG=$LIBXRAY_VERSION
COMMIT=$LIBXRAY_COMMIT
OUT=Frameworks/LibXray.xcframework

die() { echo "СТОП: $*" >&2; exit 1; }
[[ $TAG =~ ^v[0-9]{2}\.[0-9]{1,2}\.[0-9]{1,2}$ && $COMMIT =~ ^[0-9a-f]{7,40}$ ]] || die "неверная запись в libxray.version"

if [[ -d $OUT && ${1:-} != force ]]; then
  echo "уже есть: $OUT (force — пересобрать)"
  exit 0
fi

[[ $(uname) == Darwin ]] || die "нужна macOS с Xcode"
command -v go >/dev/null || die "нет Go"
# Тулчейн — как у выпусков Xray и Android-сборки; нужного нет — Go скачает сам.
export GOTOOLCHAIN=go1.27.3
command -v xcrun >/dev/null || die "нет Xcode (xcrun)"

# Каталог сборки — один и тот же на любой машине (как в app/scripts/build-libxray.sh): путь libXray попадает в
# сведения о сборке Go, и случайный каталог делал бы библиотеку из одного исходника разной.
tmp=/tmp/podbor-libxray-ios
rm -rf "$tmp"
mkdir -p "$tmp"
trap 'rm -rf "$tmp"' EXIT
git clone -q --depth 1 --branch "$TAG" https://github.com/XTLS/libXray "$tmp/libXray"
cd "$tmp/libXray"
[[ $(git rev-parse --short=7 HEAD) == "${COMMIT:0:7}" ]] || die "тег $TAG указывает на другой коммит"

# Версия x/mobile — ровно та, что в go.mod libXray.
mobile=$(go list -m -f '{{.Version}}' golang.org/x/mobile)
[[ -n $mobile ]] || die "не определилась версия golang.org/x/mobile"
go get -tool "golang.org/x/mobile/cmd/gobind@$mobile"
GOBIN="$tmp/bin" go install "golang.org/x/mobile/cmd/gomobile@$mobile"
export PATH="$tmp/bin:$PATH"
gomobile init

gomobile bind -target ios,iossimulator -iosversion 15.0 -trimpath \
  -ldflags="-checklinkname=0 -s -w -buildid="

cd - >/dev/null
mkdir -p Frameworks
rm -rf "$OUT"
cp -R "$tmp/libXray/LibXray.xcframework" "$OUT"
echo "готово: $OUT ($(du -sh "$OUT" | cut -f1)), x/mobile $mobile, $(go version | cut -d' ' -f3)"
