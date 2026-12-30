<p align="center"><img src="docs/logo.png" alt="Zettelium" width="128"></p>

# Zettelium Desktop

English | [Français](README.fr.md)

A Zettelkasten note-taking application using the [txt2tags](https://txt2tags.org/) or markdown syntax, written in Kotlin with Compose for Desktop. Your notes stay plain text files in the folders you choose.

Other versions: [Zettelium for Android](https://github.com/luginf/zettelium-android) and a browser version, [zettelium-web](https://github.com/luginf/zettelium-web) ([try it online](https://luginf.github.io/zettelium-web/zettelium.html)). Plugins for all versions: [zettelium-plugins](https://github.com/luginf/zettelium-plugins).

![Zettelium desktop editing a note](docs/screenshot.png)

## Download

From the [latest release](https://github.com/luginf/zettelium-desktop/releases/latest), Java included:

- Debian, Ubuntu and derivatives (amd64): `zettelium-desktop_<version>_amd64.deb` (`sudo apt install ./zettelium-desktop_*_amd64.deb`), adds Zettelium to the applications menu
- Linux x86_64: `Zettelium-x86_64.AppImage` (`chmod +x`, then run it)
- Windows x64 (experimental): `zettelium-windows-x64.zip`, unzip and run `Zettelium.exe`

## Features

- Several repositories (folders), with subfolders and an identifying color
- Editor with syntax highlighting, preview, table of contents and checkboxes
- `[[target|id]]` links, backlinks, ID generation, link repair
- Search by name, content or `#tag`, favorites
- Reorderable tabs, configurable keyboard shortcuts
- QOwnNotes-compatible note encryption, backups
- JavaScript plugins, color themes, custom fonts
- Interface in French, English, Spanish and German

## Build and run

A JDK 21 is required. On Linux:

```sh
./gradlew :app:createDistributable
./zettelium-desktop.sh
```

Tests: `./gradlew :app:test`

The configuration is stored in `~/.config/zettelium/`.

Open a single file without adding it to a repository: `./zettelium-desktop.sh notes.md` (or `Zettelium-x86_64.AppImage notes.md`).

## Troubleshooting

If the app crashes with a `SIGSEGV` in the graphics driver (seen with the proprietary NVIDIA driver, in `libnvidia-glcore`, during OpenGL rendering), launch it with software rendering:

```sh
SKIKO_RENDER_API=SOFTWARE ./zettelium-desktop.sh
```

This avoids the GPU driver but is slower, especially on very large notes.

## AppImage

`./build-appimage.sh` (appimagetool, zsync, curl, python3, inkscape) produces `app/build/appimage/Zettelium-x86_64.AppImage`.

## Debian package

`./build-deb.sh` (dpkg-deb, curl, python3) produces `app/build/deb/zettelium-desktop_<version>_amd64.deb`, Java included, with the menu entry and icon.

## Windows (experimental)

```sh
./build-windows.sh
```

This script, run from Linux (mingw-w64, curl, python3, zip, unzip), produces a portable archive `app/build/windows/zettelium-windows-x64.zip`: unzip it and run `Zettelium.exe`. The configuration is in `%APPDATA%\Zettelium`.

This version has only been tried under Wine, not on a real Windows.

## Developer documentation (in French)

`PLAN.md` (architecture), `SKILLS.md` (structure and conventions), `CLAUDE.md` (development log).

## License

2-clause BSD, see `LICENSE`. The recognized syntax follows that of [txt2tags](https://txt2tags.org/), some of whose regular expressions are adapted.
