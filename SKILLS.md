# Zettelium Desktop — référence développeur

Ce fichier documente la structure du projet et les conventions techniques. Pour le
*pourquoi* des décisions d'architecture, voir `CLAUDE.md` et le détail complet dans
`PLAN.md`. Mis à jour au fil de l'implémentation.

---

## Stack

| Aspect | Choix |
|---|---|
| Langage | Kotlin (JVM), même version que zettelium-android (2.0.20) |
| UI | Compose Multiplatform for Desktop (`org.jetbrains.compose` 1.7.1) |
| Persistance | Aucune base — index en mémoire (`Indexer`), config `.ini` locale (`AppConfig`) |
| Stockage des notes | `java.io.File` direct |
| Sélection de dossier | `javax.swing.JFileChooser` |
| Build | Gradle (Kotlin DSL), wrapper 8.14.3 |
| JDK | 21 dans cet environnement de développement (pas de JDK 17 disponible — voir `app/build.gradle.kts`, `jvmToolchain(21)`) ; ramener à 17 si souhaité sur le poste réel, aucune API spécifique à 21 n'est utilisée |

**Piège Gradle** (documenté dans l'historique de ce projet) : le `gradle` système de
cette machine est une antiquité 4.4.1, incompatible avec Kotlin/Compose modernes. Utiliser
`./gradlew` (une fois le wrapper généré, déjà fait) ou, pour régénérer le wrapper depuis
zéro, un Gradle 8.x déjà en cache :
`~/.gradle/wrapper/dists/gradle-8.14.3-all/*/gradle-8.14.3/bin/gradle wrapper --gradle-version 8.14.3`.

---

## Structure du projet

```
zettelium-desktop/
  PLAN.md / CLAUDE.md / SKILLS.md
  settings.gradle.kts          -- repos + include(":app")
  build.gradle.kts             -- déclare les versions de plugins (apply false)
  gradlew / gradle/wrapper/    -- wrapper 8.14.3
  app/
    build.gradle.kts           -- plugins Kotlin JVM + Compose Desktop, deps, mainClass
    src/main/kotlin/com/zettelium/app/
      Main.kt                  -- point d'entrée `application { Window { ... } }`
      crypto/
        NoteCrypto.kt           -- porté tel quel (Android)
      parser/
        Txt2Tags*.kt             -- porté tel quel (Android) : Regexes/Ast/Inline/Parser/
                                    Summary/Toc/Checklist
        ZettelkastenLinks.kt     -- porté tel quel (Android)
      data/
        Repository.kt / Note.kt / Link.kt   -- data class simples, PAS Room
        storage/
          IniConfigStore.kt      -- porté tel quel (Android) : format .ini seulement
          TagExtractor.kt        -- porté tel quel (Android)
          FileRepositoryAccess.kt -- accès disque java.io.File (lister/lire/écrire,
                                     navigation, sauvegardes, dossiers réservés,
                                     renommer/déplacer/dupliquer/supprimer une note --
                                     round 4)
          Indexer.kt              -- index en mémoire, cache par lastModified ;
                                     searchByContent/tagCounts (scan à la demande, Phase 4)
          AppConfig.kt             -- registre de dépôts + réglages (extensions, motif/
                                     format d'ID, tri, palette/police d'éditeur, langue —
                                     Phase 6), config locale (~/.config/zettelium/
                                     config.ini) + export durable (zettelium.ini dans le
                                     dépôt primaire)
          LinkRepair.kt            -- Phase 5 : port fidèle de la logique optimisée round
                                     16 Android (un scan de contenu par note, pas
                                     O(notes × zkId)) — repairAllLinks/findBacklinks
      i18n/
        Strings.kt                -- Phase 6 : i18n FR/EN via java.util.ResourceBundle,
                                     Strings.currentLocale état Compose (mutableStateOf)
      ui/
        SExprEval.kt / RpnEval.kt / MathExprEval.kt / InfixEval.kt  -- portés tels quels
        EditorSearch.kt / EditorFormatting.kt / EditorUndoStack.kt
          / EditorColorSchemes.kt                                   -- portés tels quels
        EditorFonts.kt            -- adapté : 4 familles génériques Compose
        AppState.kt                -- ZetteliumAppState (index + config + écran +
                                       hasUnsavedChanges/saveCurrentEditor pour le
                                       garde-fou fenêtre, voir Main.kt)
        ZetteliumApp.kt             -- dispatcher d'écran (when sur Screen), reçoit son
                                       ZetteliumAppState en paramètre (créé par Main.kt)
        RepositoryPickerScreen.kt    -- liste des dépôts, JFileChooser, entrées recherche/réglages
        BrowserScreen.kt              -- navigateur de fichiers, recherche, réparer les liens
        EditorScreen.kt                -- Phase 2-6 : BasicTextField + coloration
                                          syntaxique, bascule aperçu, undo/redo, recherche,
                                          insertion ID/lien, backlinks, garde-fou de sortie
        PreviewScreen.kt               -- Phase 3 : rendu AST -> Compose Desktop natif
        SyntaxHighlighting.kt          -- Phase 3 : computeSyntaxSpans (pur, testé) +
                                          SyntaxHighlightTransformation (VisualTransformation)
        SearchScreen.kt                -- Phase 4 : recherche 3 modes, portée dépôt/tous
        TagBrowserPanel.kt             -- Phase 4 : liste des tags + comptage (Dialog)
        BacklinksPanel.kt              -- Phase 5 : liste des backlinks (Dialog)
        SettingsScreen.kt              -- Phase 6 : écran Réglages
        MoveNoteDialog.kt              -- round 4 : sélecteur dépôt/sous-dossier (déplacer)
        ColorPickerDialog.kt           -- round 4 : couleur de dépôt (palette fixe)
        BackupRestoreDialog.kt         -- round 4 : liste des sauvegardes d'une note
    src/main/resources/i18n/
      Messages_fr.properties / Messages_en.properties  -- Phase 6 : bundles ResourceBundle
    src/test/kotlin/com/zettelium/app/
      (mêmes noms de fichiers/classes que app/src/test/java côté Android pour les modules
       portés à l'identique, + tests nouveaux pour la logique propre à ce port :
       SyntaxHighlightingTest, IndexerTest, LinkRepairTest, StringsTest — ces derniers
       sur de vrais fichiers temporaires quand ils touchent java.io.File, voir convention
       ci-dessous)
```

---

## Pourquoi le package reste `com.zettelium.app`

Décision explicite (documentée dans PLAN.md section 1) : garder exactement le même
package que `zettelium-android` pour que les fichiers purs listés ci-dessus se copient
**sans aucune modification de `package`/`import`** — un futur portage d'un nouveau module
pur (ex. `LinkRepair.kt`, Phase 5) peut se faire par simple `cp`, comme cette session l'a
fait pour tous les modules déjà portés. Si ce choix devient gênant (collision de classes
si jamais ce module dépendait un jour d'`zettelium-android` en tant que dépendance Gradle
— peu probable, la famille réutilise toujours par copie, jamais par dépendance de module),
revoir cette décision explicitement plutôt que la laisser diverger silencieusement.

---

## Conventions de code à respecter

- **Jamais de base de données** — l'index (`Indexer`) est une `Map` en mémoire,
  reconstruite par scan du dépôt. Ne jamais y stocker une donnée qui n'existe pas aussi
  dans les fichiers texte (voir CLAUDE.md, "Ne jamais faire").
- **Parseur txt2tags = banque de regex + machine à états**, hérité tel quel d'Android —
  ne pas le réécrire en parseur récursif descendant, ne pas diverger de la banque de
  regex source (`Txt2TagsRegexes.kt`) sans le faire aussi côté Android/web.
- **Détection d'ID Zettelkasten** : toujours retirer les liens `[[cible|id]]` existants
  du texte avant de chercher l'ID *propre* de la note — déjà géré par
  `ZettelkastenLinks.extractId`, porté tel quel, ne pas le redupliquer ailleurs.
- **Le motif de détection d'ID est configurable** (`AppConfigState.idPattern`,
  `Indexer.indexRepository` le reçoit en paramètre à chaque appel, jamais codé en dur) —
  un changement de motif doit forcer une réindexation complète (`Indexer` compare le
  motif au dernier appel et force `forceFull` automatiquement, voir son code).
- **`backups/` et `plugins/` sont des noms de sous-dossiers réservés**
  (`FileRepositoryAccess.BACKUPS_DIR_NAME`/`PLUGINS_DIR_NAME`) — exclus de
  `listChildren`/`listNoteFilesRecursive` à tous les niveaux, même si les greffons ne
  sont pas encore exécutables sur ce port (cohérence d'un dépôt partagé avec les 2
  autres ports).
- **`java.io.File` est explicitement autorisé ici** (contrairement à Android où il est
  interdit sur un dossier de dépôt, réservé à `filesDir`) — c'est LE mécanisme de
  stockage de ce port (PLAN.md décision 4), pas une exception à justifier à chaque
  usage.
- **Chaînes visibles par l'utilisateur : toujours via `tr("clé", ...)`**
  (`com.zettelium.app.i18n.tr`), jamais de littéral français/anglais en dur dans un
  composable — ajouter la clé aux DEUX fichiers `.properties`
  (`src/main/resources/i18n/Messages_fr.properties`/`Messages_en.properties`), même
  valeur des deux côtés au pire (mieux qu'une chaîne manquante, qui retombe
  silencieusement sur la clé elle-même — voir `Strings.tr`).
- **Tester la logique touchant `java.io.File` sur de vrais fichiers temporaires**
  (`Files.createTempDirectory(...)`), jamais de mock/fixture en mémoire pure pour ce
  genre de module — voir `LinkRepairTest.kt`/`IndexerTest.kt`, cohérent avec la
  préférence déjà établie côté famille (vérifier contre des fichiers réels via des
  copies isolées).
- **Coloration syntaxique/rendu preview : mécanisme Compose Desktop idiomatique, pas
  une copie du mécanisme Android** — `VisualTransformation`/`AnnotatedString` plutôt
  qu'`Editable`/spans mutables sur un widget natif. Le DÉCOUPAGE logique (quelle syntaxe
  produit quel style, quelle banque de regex) reste le même ; le MÉCANISME
  d'application ne l'est pas — voir `SyntaxHighlighting.kt`/`PreviewScreen.kt` pour le
  raisonnement détaillé.
- **Panneaux modaux (sélecteur de lien, backlinks, tags) : `androidx.compose.ui.window
  .Dialog`**, pas de tentative de reproduire un `ModalBottomSheet` façon Android (aucune
  convention desktop pour une feuille glissant depuis le bas).

---

## Comment lancer / tester / builder

Toutes les commandes ci-dessous utilisent `./gradlew` (wrapper 8.14.3, déjà généré).

```sh
./gradlew :app:compileKotlin   # compilation seule, la plus rapide pour un cycle court
./gradlew :app:test            # suite de tests JVM (JUnit4, mêmes cas qu'Android)
./gradlew build                # compile + test + jar
./gradlew :app:createDistributable  # empaquette une distribution native complète
                                     # (jlink + lanceur natif) sous
                                     # app/build/compose/binaries/main/app/
./gradlew :app:run             # lance l'UI graphique — NE FONCTIONNE PAS dans
                                # l'environnement sandbox de développement (voir
                                # CLAUDE.md, limite Skiko/Xvfb) ; à essayer sur un
                                # poste réel avec GPU/pilotes normaux
```

**Limite connue de l'environnement de développement** : `:app:run`/le rendu graphique
réel ne peuvent pas être vérifiés ici — Skiko échoue à l'initialisation dans le Xvfb
sandboxé (`RenderException: Cannot create Linux GL context`, déjà rencontré pendant
l'étude de faisabilité). `compileKotlin`/`test`/`build`/`createDistributable` sont
vérifiables et vérifiés ; le rendu visuel ne l'est pas — ne jamais prétendre l'inverse
dans ce projet.

---

## Notes sur les dépendances Compose Desktop

- Repository supplémentaire nécessaire : `https://maven.pkg.jetbrains.space/public/p/compose/dev`
  (déclaré dans `settings.gradle.kts`, `pluginManagement` ET `dependencyResolutionManagement`)
  — certains artefacts Compose Desktop/Skiko n'existent que là selon la version, gardé au
  cas où même si `mavenCentral()` a suffi dans cette session.
- Le plugin Compose (`org.jetbrains.compose`) fournit `compose.desktop.currentOs`,
  `compose.material3`, `compose.materialIconsExtended` via l'objet `compose` généré par le
  plugin, PAS des coordonnées Maven écrites à la main — voir `app/build.gradle.kts`.
- Kotlin 2.0+ exige le plugin séparé `org.jetbrains.kotlin.plugin.compose` (le compilateur
  Compose a été extrait du plugin `org.jetbrains.compose` vers le dépôt Kotlin lui-même à
  partir de Kotlin 2.0) — les deux plugins sont nécessaires ensemble, ne pas en retirer un
  en pensant que l'autre suffit.

## Lancement et tests graphiques (2026-11-27)

`zettelium-desktop.sh` / `run.sh` lancent la distribution construite avec le Java 21 du système
(et non le lanceur natif, lent) : voir CLAUDE.md. Tests graphiques uniquement sous écran
virtuel : `env -u WAYLAND_DISPLAY xvfb-run -a ...`, jamais sur `:0`. Le rendu logiciel de Skiko
y fonctionne (l'avertissement "Cannot create Linux GL context" est alors normal).

## Construire la version Windows

`./build-windows.sh` (mingw-w64, curl, zip, unzip). Résultat : `app/build/windows/zettelium-windows-x64.zip`. Voir CLAUDE.md.
