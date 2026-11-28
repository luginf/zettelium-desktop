#!/bin/sh
# Lance l'application construite par `./gradlew :app:createDistributable` avec le Java 21
# du système. Le lanceur natif de jpackage exécute `dpkg -S` à chaque démarrage (environ
# 2,4 s perdues ici), et son runtime réduit ne permet pas l'archive CDS.
APPDIR="$(dirname "$(readlink -f "$0")")/app/build/compose/binaries/main/app/zettelium-desktop/lib/app"
JAVA="${ZETTELIUM_JAVA:-/usr/lib/jvm/java-21-openjdk-amd64/bin/java}"
CFG="$APPDIR/zettelium-desktop.cfg"

[ -x "$JAVA" ] && [ -f "$CFG" ] || exec "$APPDIR/../../bin/zettelium-desktop" "$@"

# Classes préchargées, par utilisateur ; régénérées si l'application ou Java change.
CACHE="${XDG_CACHE_HOME:-$HOME/.cache}/zettelium"
mkdir -p "$CACHE" 2>/dev/null
JSA="$CACHE/app.jsa"
# Java ne remplace pas une archive périmée (en lecture seule) : la supprimer nous-mêmes.
if [ "$CFG" -nt "$JSA" ] || [ "${JAVA%/bin/java}/lib/modules" -nt "$JSA" ]; then rm -f "$JSA"; fi

# Options et classpath lus dans le .cfg généré par la construction.
CP=""
set -- com.zettelium.app.MainKt "$@"
OPTS=""
while IFS= read -r line; do
    case "$line" in
        app.classpath=*) v=${line#app.classpath=}; CP="$CP${CP:+:}$APPDIR/${v#\$APPDIR/}" ;;
        java-options=*)
            v=${line#java-options=}
            case "$v" in *'$APPDIR'*) v="${v%%\$APPDIR*}$APPDIR${v#*\$APPDIR}" ;; esac
            OPTS="$OPTS$v
" ;;
    esac
done < "$CFG"

# Une option par ligne : découpage sur le saut de ligne seul (chemins avec espaces).
IFS='
'
set -f
exec "$JAVA" $OPTS -XX:+AutoCreateSharedArchive "-XX:SharedArchiveFile=$JSA" \
    -Xlog:cds=off -Xlog:cds+dynamic=off -cp "$CP" "$@"
