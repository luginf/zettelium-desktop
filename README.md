# Zettelium Desktop

Application de prise de notes Zettelkasten en syntaxe [txt2tags](https://txt2tags.org/), écrite en Kotlin avec Compose for Desktop. Les notes restent de simples fichiers texte dans les dossiers de votre choix.

Une version navigateur existe aussi : [zettelium-web](https://github.com/luginf/zettelium-web) ([essayer en ligne](https://luginf.github.io/zettelium-web/zettelium.html)).

## Fonctions

- Plusieurs dépôts (dossiers), avec sous-dossiers et couleur d'identification
- Éditeur avec coloration syntaxique, aperçu, sommaire et cases à cocher
- Liens `[[cible|id]]`, liens entrants, génération d'identifiants, réparation des liens
- Recherche par nom, contenu ou `#tag`, favoris
- Onglets réorganisables, raccourcis clavier réglables
- Chiffrement de notes compatible QOwnNotes, sauvegardes
- Greffons JavaScript, thèmes de couleurs, polices personnalisées
- Interface en français et en anglais

## Compiler et lancer

Il faut un JDK 21. Sous Linux :

```sh
./gradlew :app:createDistributable
./zettelium-desktop.sh
```

Tests : `./gradlew :app:test`

La configuration est enregistrée dans `~/.config/zettelium/`.

## Windows (expérimental)

```sh
./build-windows.sh
```

Le script, à lancer depuis Linux (mingw-w64, curl, python3, zip, unzip), produit une archive portable `app/build/windows/zettelium-windows-x64.zip` : la décompresser puis lancer `Zettelium.exe`. La configuration est dans `%APPDATA%\Zettelium`.

Cette version n'a été essayée que sous Wine, pas sur un vrai Windows.

## Documentation de développement

`PLAN.md` (architecture), `SKILLS.md` (structure et conventions), `CLAUDE.md` (journal de développement).

## Licence

BSD 2 clauses, voir `LICENSE`. La reconnaissance de la syntaxe txt2tags (`Txt2TagsRegexes.kt`) est portée d'un code issu de [txt2tags](https://txt2tags.org/), distribué sous GPL 2 ou ultérieure.
