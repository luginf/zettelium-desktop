<p align="center"><img src="docs/logo.png" alt="Zettelium" width="128"></p>

# Zettelium Desktop

[English](README.md) | Français

Application de prise de notes Zettelkasten en syntaxe [txt2tags](https://txt2tags.org/) ou markdown, écrite en Kotlin avec Compose for Desktop. Les notes restent de simples fichiers texte dans les dossiers de votre choix.

Autres versions : [Zettelium pour Android](https://github.com/luginf/zettelium-android) et une version navigateur, [zettelium-web](https://github.com/luginf/zettelium-web) ([essayer en ligne](https://luginf.github.io/zettelium-web/zettelium.html)). Greffons pour toutes les versions : [zettelium-plugins](https://github.com/luginf/zettelium-plugins).

![Zettelium desktop pendant la modification d'une note](docs/screenshot.png)

## Téléchargement

Depuis la [dernière version publiée](https://github.com/luginf/zettelium-desktop/releases/latest), Java inclus :

- Debian, Ubuntu et dérivées (amd64) : `zettelium-desktop_<version>_amd64.deb` (`sudo apt install ./zettelium-desktop_*_amd64.deb`), ajoute Zettelium au menu des applications
- Linux x86_64 : `Zettelium-x86_64.AppImage` (`chmod +x`, puis la lancer)
- Windows x64 (expérimental) : `zettelium-windows-x64.zip`, à dézipper, lancer `Zettelium.exe`

## Fonctions

- Plusieurs dépôts (dossiers), avec sous-dossiers et couleur d'identification
- Éditeur avec coloration syntaxique, aperçu, sommaire et cases à cocher
- Liens `[[cible|id]]`, liens entrants, génération d'identifiants, réparation des liens
- Recherche par nom, contenu ou `#tag`, favoris
- Onglets réorganisables, raccourcis clavier réglables
- Chiffrement de notes compatible QOwnNotes, sauvegardes
- Greffons JavaScript, thèmes de couleurs, polices personnalisées
- Interface en français, anglais, espagnol et allemand

## Compiler et lancer

Il faut un JDK 21. Sous Linux :

```sh
./gradlew :app:createDistributable
./zettelium-desktop.sh
```

Tests : `./gradlew :app:test`

La configuration est enregistrée dans `~/.config/zettelium/`.

Ouvrir un fichier seul, sans le faire entrer dans un dépôt : `./zettelium-desktop.sh notes.md` (ou `Zettelium-x86_64.AppImage notes.md`).

## Dépannage

Si l'application plante avec un `SIGSEGV` dans le pilote graphique (observé avec le pilote NVIDIA propriétaire, dans `libnvidia-glcore`, pendant le rendu OpenGL), la lancer avec le rendu logiciel :

```sh
SKIKO_RENDER_API=SOFTWARE ./zettelium-desktop.sh
```

Cela évite le pilote GPU mais est plus lent, surtout sur les très grosses notes.

## AppImage

`./build-appimage.sh` (appimagetool, zsync, curl, python3, inkscape) produit `app/build/appimage/Zettelium-x86_64.AppImage`.

## Paquet Debian

`./build-deb.sh` (dpkg-deb, curl, python3) produit `app/build/deb/zettelium-desktop_<version>_amd64.deb`, Java inclus, avec l'entrée de menu et l'icône.

## Windows (expérimental)

```sh
./build-windows.sh
```

Le script, à lancer depuis Linux (mingw-w64, curl, python3, zip, unzip), produit une archive portable `app/build/windows/zettelium-windows-x64.zip` : la décompresser puis lancer `Zettelium.exe`. La configuration est dans `%APPDATA%\Zettelium`.

Cette version n'a été essayée que sous Wine, pas sur un vrai Windows.

## Documentation de développement

`PLAN.md` (architecture), `SKILLS.md` (structure et conventions), `CLAUDE.md` (journal de développement).

## Licence

BSD 2 clauses, voir `LICENSE`. La syntaxe reconnue suit celle de [txt2tags](https://txt2tags.org/), dont certaines expressions régulières sont adaptées.
