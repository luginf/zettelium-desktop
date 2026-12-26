#!/bin/sh
# Télécharge une fois le JRE Temurin 21 (Linux x64) dans linux/cache/jre.tar.gz.
# Utilisé par build-appimage.sh et build-deb.sh.
set -eu
CACHE="$(dirname "$0")/cache"
mkdir -p "$CACHE"
[ -f "$CACHE/jre.tar.gz" ] && exit 0
API='https://api.adoptium.net/v3/assets/latest/21/hotspot?architecture=x64&image_type=jre&os=linux&vendor=eclipse'
curl -sSfL "$API" -o "$CACHE/assets.json"
set -- $(python3 -I -c 'import json,sys; p=json.load(open(sys.argv[1]))[0]["binary"]["package"]; print(p["link"], p["checksum"])' "$CACHE/assets.json")
curl -sSfL "$1" -o "$CACHE/jre.part"
echo "$2  $CACHE/jre.part" | sha256sum -c -
mv "$CACHE/jre.part" "$CACHE/jre.tar.gz"
