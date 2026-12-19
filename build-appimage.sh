#!/bin/sh
# Construit app/build/appimage/Zettelium-x86_64.AppImage (et son .zsync), JRE Temurin 21 inclus.
# Requiert appimagetool, zsync, curl, python3.
set -eu
cd "$(dirname "$0")"
ROOT=$PWD
OUT=app/build/appimage
CACHE=linux/cache
APPDIR=$OUT/Zettelium.AppDir
rm -rf "$OUT/Zettelium.AppDir" "$OUT/libs" "$OUT/jre"
./gradlew -q :app:linuxLibs

mkdir -p "$CACHE"
if [ ! -f "$CACHE/jre.tar.gz" ]; then
    API='https://api.adoptium.net/v3/assets/latest/21/hotspot?architecture=x64&image_type=jre&os=linux&vendor=eclipse'
    curl -sSfL "$API" -o "$CACHE/assets.json"
    set -- $(python3 -I -c 'import json,sys; p=json.load(open(sys.argv[1]))[0]["binary"]["package"]; print(p["link"], p["checksum"])' "$CACHE/assets.json")
    curl -sSfL "$1" -o "$CACHE/jre.part"
    echo "$2  $CACHE/jre.part" | sha256sum -c -
    mv "$CACHE/jre.part" "$CACHE/jre.tar.gz"
fi

mkdir -p "$APPDIR/app" "$OUT/jre"
tar -xzf "$CACHE/jre.tar.gz" -C "$OUT/jre"
mv "$OUT"/jre/* "$APPDIR/runtime"
rmdir "$OUT/jre"
cp "$OUT"/libs/*.jar "$APPDIR/app/"
cp LICENSE "$APPDIR/"
cp linux/zettelium-desktop.png "$APPDIR/zettelium-desktop.png"
cp "$APPDIR/zettelium-desktop.png" "$APPDIR/.DirIcon"

cat > "$APPDIR/AppRun" <<'RUN'
#!/bin/sh
HERE="$(dirname "$(readlink -f "$0")")"
# Rapport de crash JVM sur le Bureau (visible, facile à joindre à un signalement, pas /tmp).
LOGDIR="$(xdg-user-dir DESKTOP 2>/dev/null)"
[ -d "$LOGDIR" ] || LOGDIR="$HOME"
exec "$HERE/runtime/bin/java" -XX:TieredStopAtLevel=1 -Dcompose.application.configure.swing.globals=true \
    -XX:-CreateCoredumpOnCrash -XX:ErrorFile="$LOGDIR/zettelium_hs_err_%p.log" \
    -cp "$HERE/app/*" com.zettelium.app.MainKt "$@"
RUN
chmod +x "$APPDIR/AppRun"

cat > "$APPDIR/zettelium-desktop.desktop" <<'DESKTOP'
[Desktop Entry]
Type=Application
Name=Zettelium
Comment=Zettelkasten notes in plain text files
Exec=AppRun %F
Icon=zettelium-desktop
Categories=Office;
Terminal=false
DESKTOP

cd "$OUT"
rm -f Zettelium-x86_64.AppImage Zettelium-x86_64.AppImage.zsync
ARCH=x86_64 appimagetool --appimage-extract-and-run \
    -u 'gh-releases-zsync|luginf|zettelium-desktop|latest|Zettelium-*x86_64.AppImage.zsync' \
    Zettelium.AppDir Zettelium-x86_64.AppImage
ls -lh "$ROOT/$OUT"/Zettelium-x86_64.AppImage*
