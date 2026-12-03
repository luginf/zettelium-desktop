#!/bin/sh
# Construit app/build/windows/zettelium-windows-x64.zip (portable) depuis Linux.
# Requiert mingw-w64, curl, zip, unzip. Télécharge une fois le JRE Temurin 21 pour Windows.
set -eu
cd "$(dirname "$0")"
OUT=app/build/windows
CACHE=windows/cache
./gradlew -q :app:windowsLibs

mkdir -p "$CACHE"
if [ ! -f "$CACHE/jre.zip" ]; then
    API='https://api.adoptium.net/v3/assets/latest/21/hotspot?architecture=x64&image_type=jre&os=windows&vendor=eclipse'
    curl -sSfL "$API" -o "$CACHE/assets.json"
    set -- $(python3 -I -c 'import json,sys; p=json.load(open(sys.argv[1]))[0]["binary"]["package"]; print(p["link"], p["checksum"])' "$CACHE/assets.json")
    curl -sSfL "$1" -o "$CACHE/jre.part"
    echo "$2  $CACHE/jre.part" | sha256sum -c -
    mv "$CACHE/jre.part" "$CACHE/jre.zip"
fi
rm -rf "$OUT/Zettelium/runtime" "$OUT/jre" "$OUT/zettelium-windows-x64.zip"
unzip -q "$CACHE/jre.zip" -d "$OUT/jre"
mv "$OUT"/jre/* "$OUT/Zettelium/runtime"
rmdir "$OUT/jre"

x86_64-w64-mingw32-windres windows/launcher.rc -O coff -o "$OUT/launcher-res.o"
x86_64-w64-mingw32-gcc -O2 -municode -mwindows -finput-charset=UTF-8 \
    windows/launcher.c "$OUT/launcher-res.o" -o "$OUT/Zettelium/Zettelium.exe"
rm -f "$OUT/launcher-res.o"
(cd "$OUT" && zip -qr zettelium-windows-x64.zip Zettelium)
ls -lh "$OUT/zettelium-windows-x64.zip"
