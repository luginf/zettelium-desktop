#!/bin/sh
# Construit app/build/deb/zettelium-desktop_<version>_amd64.deb, JRE Temurin 21 inclus,
# avec l'entrée de menu (.desktop) et l'icône. Requiert dpkg-deb, curl, python3.
# Pas le `packageDeb` de jpackage : son lanceur exécute `dpkg -S` à chaque démarrage (environ 2,4 s).
set -eu
umask 022
cd "$(dirname "$0")"
OUT=app/build/deb
VERSION=$(sed -n 's/.*packageVersion = "\(.*\)".*/\1/p' app/build.gradle.kts)
PKG=$OUT/root
LIB=$PKG/usr/lib/zettelium-desktop
DOC=$PKG/usr/share/doc/zettelium-desktop
DEB=$OUT/zettelium-desktop_${VERSION}_amd64.deb
rm -rf "$PKG" "$OUT/jre" "$DEB"
./gradlew -q :app:linuxLibs
linux/fetch-jre.sh

mkdir -p "$LIB/app" "$OUT/jre" "$DOC" "$PKG/usr/bin" "$PKG/DEBIAN" \
    "$PKG/usr/share/applications" "$PKG/usr/share/icons/hicolor/512x512/apps"
tar -xzf linux/cache/jre.tar.gz -C "$OUT/jre"
mv "$OUT"/jre/* "$LIB/runtime"
rmdir "$OUT/jre"
cp app/build/appimage/libs/*.jar "$LIB/app/"
cp LICENSE "$DOC/copyright"
cp linux/zettelium-desktop.desktop "$PKG/usr/share/applications/"
cp linux/zettelium-desktop.png "$PKG/usr/share/icons/hicolor/512x512/apps/"

cat > "$PKG/usr/bin/zettelium-desktop" <<'RUN'
#!/bin/sh
LIB=/usr/lib/zettelium-desktop
# Rapport de crash JVM sur le Bureau, comme l'AppImage.
LOGDIR="$(xdg-user-dir DESKTOP 2>/dev/null)"
[ -d "$LOGDIR" ] || LOGDIR="$HOME"
exec "$LIB/runtime/bin/java" -XX:TieredStopAtLevel=1 -Dcompose.application.configure.swing.globals=true \
    -XX:-CreateCoredumpOnCrash -XX:ErrorFile="$LOGDIR/zettelium_hs_err_%p.log" \
    -cp "$LIB/app/*" com.zettelium.app.MainKt "$@"
RUN
chmod -R u=rwX,go=rX "$PKG"
chmod 755 "$PKG/usr/bin/zettelium-desktop"

cat > "$PKG/DEBIAN/control" <<CONTROL
Package: zettelium-desktop
Version: $VERSION
Architecture: amd64
Maintainer: luginf <274086518+luginf@users.noreply.github.com>
Installed-Size: $(du -sk "$PKG/usr" | cut -f1)
Depends: libc6 (>= 2.17), libasound2 | libasound2t64, libfontconfig1, libgl1, libx11-6, libxext6, libxi6, libxrender1, libxtst6, zlib1g
Recommends: xdg-utils, xdg-user-dirs
Section: editors
Priority: optional
Homepage: https://github.com/luginf/zettelium-desktop
Description: Zettelkasten notes in plain text files
 Note editor for txt2tags (and optionally Markdown) text files, with
 repositories, links between notes, backlinks, tags, search, preview and
 JavaScript plugins. A Java runtime is included.
CONTROL
dpkg-deb --root-owner-group -Zxz --build "$PKG" "$DEB" >/dev/null
ls -lh "$DEB"
