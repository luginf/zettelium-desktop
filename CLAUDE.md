# Zettelium Desktop

Portage Linux desktop de [`zettelium-android`](../zettelium-android/) en
Kotlin/Compose for Desktop (JVM), sur le principe de portage déjà utilisé par
`zettelium-web` (voir [`../zettelium-web/CLAUDE.md`](../zettelium-web/CLAUDE.md) pour le
portage web frère).

Voir `PLAN.md` pour le plan d'action complet (décisions d'architecture avec leur
justification, modèle de données, réutilisation de zettelium-android, gaps connus,
phasage) et `SKILLS.md` pour la référence développeur (structure du projet, conventions
de code, comment lancer/tester/builder).

## Statut

**Round 1 (2026-08-24) — lancement du portage : squelette Gradle + Phase 1/2 minimales**.
Décision de lancer un vrai portage prise par l'utilisateur ("regarde ce portage
zettelium-desktop fais tout ce que tu peux cela m'intéresse"), après l'étude de
faisabilité menée le 2026-08-03 (résumée ci-dessous, section "Étude de faisabilité
2026-08-03" — son contenu vivait auparavant seul dans ce fichier, avant que le projet
n'ait le moindre code).

- **Build** : Kotlin JVM 2.0.20 + Compose Multiplatform for Desktop 1.7.1
  (`org.jetbrains.compose` + `org.jetbrains.kotlin.plugin.compose`, requis séparément
  depuis Kotlin 2.0 — le compilateur Compose a été extrait vers le dépôt Kotlin), module
  unique `:app`. Wrapper Gradle 8.14.3 généré depuis le binaire déjà en cache
  (`~/.gradle/wrapper/dists/gradle-8.14.3-all/*/gradle-8.14.3/bin/gradle wrapper
  --gradle-version 8.14.3`) — piège du `gradle` système 4.4.1 déjà documenté, évité comme
  prévu. **JDK 17 absent de cet environnement** (seuls 11/21 installés) — `jvmToolchain`
  ramené à 21 (aucune API spécifique à 21 utilisée, à revalider/ramener à 17 sur le poste
  réel de l'utilisateur si souhaité).
- **Modules purs portés à l'identique** depuis `zettelium-android` (package
  `com.zettelium.app` inchangé, zéro modification de `package`/`import` — confirmés
  zéro-import `android`/`androidx` avant copie) : `crypto/NoteCrypto.kt` ; les 8 fichiers
  `parser/Txt2Tags*.kt`/`ZettelkastenLinks.kt` ; `ui/SExprEval.kt`/`RpnEval.kt`/
  `MathExprEval.kt`/`InfixEval.kt`/`EditorSearch.kt`/`EditorFormatting.kt`/
  `EditorUndoStack.kt`/`EditorColorSchemes.kt` ; `data/storage/TagExtractor.kt`/
  `IniConfigStore.kt`. Leurs 16 fichiers de tests JVM correspondants portés à l'identique
  (mêmes noms de classes/cas) — filet de sécurité contre une régression de portage.
  **Non repris** : `EditorFonts.kt` (mécanisme Android-spécifique, remplacé par les 4
  familles génériques Compose — voir `ui/EditorFonts.kt` desktop) et `plugin/
  PluginHost.kt` (dépend d'une AAR Android, greffons JS hors MVP — voir PLAN.md section 5,
  gap connu, GraalJS à évaluer plus tard).
- **Nouvelles classes de données** (`data/Repository.kt`/`Note.kt`/`Link.kt`, `data
  class` simples sans Room) et nouvelle couche de stockage : `FileRepositoryAccess.kt`
  (`java.io.File` direct — lister/lire/écrire des notes, navigation par dossier,
  sauvegardes horodatées, `backups`/`plugins` réservés), `Indexer.kt` (index en mémoire,
  cache par `lastModified`, réindexation complète forcée si le motif d'ID change),
  `AppConfig.kt` (registre local des dépôts + réglages dans
  `~/.config/zettelium/config.ini`, plus export durable best-effort `zettelium.ini` dans
  le dépôt primaire — voir PLAN.md section 3 pour la distinction des deux fichiers).
- **UI minimale, strict nécessaire pour compiler** (PLAN.md Phase 1/2) :
  `RepositoryPickerScreen` (liste des dépôts, ajout via `JFileChooser
  (DIRECTORIES_ONLY)`, suppression), `BrowserScreen` (navigateur de fichiers d'un
  niveau, navigation sous-dossiers, création de note), `EditorScreen` (`TextField`
  Compose standard, lecture/écriture réelle via `java.io.File`, indicateur `*` non
  enregistré). Pas de coloration syntaxique, pas d'aperçu, pas de confirmation à la
  fermeture d'une note modifiée — tous documentés comme gaps dans PLAN.md section 5,
  pas oubliés silencieusement.
- **Vérifié par compilation/tests réels** (jamais par rendu graphique — voir limite
  ci-dessous) :
  - `./gradlew :app:compileKotlin` → `BUILD SUCCESSFUL` (seulement 3 avertissements de
    dépréciation `Icons.Filled.ArrowBack`/`NoteAdd`, sans gravité).
  - `./gradlew :app:test` → `BUILD SUCCESSFUL`, **205/205 tests JVM passent** (mêmes
    classes de test qu'Android, même nombre de cas : 5 IniConfigStore, 15
    Txt2TagsChecklist, 8 NoteCrypto, 28 Txt2TagsParser, 4 Txt2TagsToc, 14
    Txt2TagsInline, 4 EditorSearch, 32 EditorFormatting, 25 ZettelkastenLinks, 10
    RpnEval, 11 InfixEval, 7 EditorUndoStack, 10 Txt2TagsSummary, 7 TagExtractor, 17
    SExprEval, 8 MathExprEval).
  - `./gradlew build` → `BUILD SUCCESSFUL` (compile + test + jar).
  - `./gradlew :app:createDistributable` → `BUILD SUCCESSFUL`, produit une distribution
    native complète avec lanceur (`app/build/compose/binaries/main/app/zettelium-desktop/
    bin/zettelium-desktop`) — confirme que tout le pipeline Compose Desktop (jlink,
    packaging) fonctionne de bout en bout, pas seulement la compilation Kotlin.
- **Non vérifié — limite déjà documentée par l'étude de faisabilité, confirmée à
  nouveau cette session** : impossible de lancer `:app:run`/l'UI graphique réelle dans
  cet environnement (Xvfb sandboxé, pas de vrai contexte GL — Skiko échoue à
  l'initialisation, `RenderException: Cannot create Linux GL context`). Aucun écran n'a
  donc été vu rendu à l'écran — la compilation/les tests/le packaging sont vérifiés, le
  rendu visuel ne l'est pas. À tester par l'utilisateur sur son poste réel (GPU/pilotes
  normaux, cohérent avec la conclusion de l'étude de faisabilité).

**Round 2 (2026-08-24) — Phases 3 à 6 (parseur/aperçu/coloration, recherche, Zettelkasten,
réglages/i18n) + garde-fou "enregistrer avant de quitter"**. Mission : avancer le plus loin
possible dans PLAN.md section 6, en vérifiant par compilation/tests réels après chaque
étape (jamais par rendu graphique, limite inchangée — voir round 1). Les quatre phases
ont été menées à terme dans cette session, plus le garde-fou noté comme gap Phase 2.

- **Phase 3 — aperçu + coloration** : `ui/PreviewScreen.kt` (nouveau, ~430 lignes) rend
  l'AST `Block`/`Inline` en Compose Desktop natif (`LazyColumn`/`ClickableText`/
  `AnnotatedString`) — port du DÉCOUPAGE de `PreviewScreen.kt` Android (mêmes cas de
  bloc/inline, même style de couleurs/titre/lien/case à cocher), mais réécrit sans
  aucune dépendance Android : images locales décodées via `org.jetbrains.skia.Image
  .makeFromEncoded` (déjà transitivement fourni par `compose.desktop.currentOs`, aucune
  dépendance ajoutée) plutôt que `BitmapFactory`/`ContentResolver`/SAF, résolues de
  façon SYNCHRONE dans `remember` (pas de `LaunchedEffect`/coroutine — un fichier local
  se décode en quelques millisecondes, contrairement à l'I/O SAF Android qui justifiait
  `withContext(Dispatchers.IO)` côté Android). `ui/SyntaxHighlighting.kt` sépare une
  fonction PURE testable en JVM (`computeSyntaxSpans`, pilotée par `Txt2TagsRegexes` —
  même banque que le parseur, jamais de divergence de syntaxe reconnue) d'un
  `VisualTransformation` (`SyntaxHighlightTransformation`) appliqué au `BasicTextField`
  de l'éditeur avec `OffsetMapping.Identity` — mécanisme RADICALEMENT différent
  d'Android (`Editable`/`ForegroundColorSpan` mutables sur un widget natif, source des
  pièges rounds 15/19bis/20 documentés côté Android) mais qui élimine structurellement
  cette classe de bug ici : un `VisualTransformation` ne change jamais la longueur ni le
  contenu du texte affiché, seulement son style, donc aucun état à réconcilier entre la
  frappe et la coloration. 10 tests JVM (`SyntaxHighlightingTest.kt`, blocs de code
  ```` ``` ````/`"""`/`'''` avec et sans identifiant de langage, titres/commentaires/
  markup dans et hors bloc).
- **Phase 4 — recherche** : `ui/SearchScreen.kt` (3 modes nom/contenu/#tag, portée dépôt
  courant ou tous les dépôts, sélecteur masqué si un seul dépôt ou pas de dépôt ambiant),
  `ui/TagBrowserPanel.kt` (liste des tags avec comptage, fenêtre modale via
  `androidx.compose.ui.window.Dialog` — voir décision ci-dessous). `Indexer
  .searchByContent`/`Indexer.tagCounts` ajoutés : scan à la demande (pas de cache, comme
  prévu par PLAN.md) — relit chaque fichier candidat à chaque frappe, coût négligeable à
  l'échelle documentée (~360 fichiers). `ZetteliumAppState.ensureIndexed`/
  `ensureAllIndexed` ajoutés au passage : **l'index n'était jusqu'ici jamais peuplé par
  un scan complet du dépôt** (seul `indexNote` sur sauvegarde existait depuis le round
  1) — corrigé en indexant (incrémental par `lastModified`, donc peu coûteux) à chaque
  ouverture de `BrowserScreen`/`SearchScreen`/`EditorScreen`, sinon la recherche
  n'aurait jamais rien trouvé avant qu'une note ait été sauvegardée au moins une fois
  depuis le lancement de l'application.
- **Phase 5 — fonctions Zettelkasten** : insertion d'ID (bouton dans la barre d'appli de
  l'éditeur, utilise `AppConfigState.idGenerationFormat` — pas un horodatage nu codé en
  dur, même précaution que le round 18 Android) et de lien (`LinkPickerDialog`,
  filtrable par nom de fichier OU par ID Zettelkasten, round 19 Android). `data/storage/
  LinkRepair.kt` (nouveau) : port FIDÈLE de la logique optimisée round 16 Android (un
  seul scan du contenu par note pour ses zkId réellement référencés, pas
  O(notes × zkId connus du dépôt)) — `repairAllLinks` (action manuelle, icône clé dans
  `BrowserScreen`) et `findBacklinks` (lecture seule, utilisé par `ui/BacklinksPanel.kt`).
  4 tests JVM sur de vrais fichiers temporaires (`Files.createTempDirectory`, cohérent
  avec la préférence utilisateur "tester contre des fichiers réels via des copies
  isolées").
- **Phase 6 — réglages/thèmes/i18n** : `ui/SettingsScreen.kt` (nouveau) — extensions
  reconnues, motif/format d'ID Zettelkasten (avec aperçu en direct via
  `ZettelkastenLinks.generateId`), tri des notes, palette de l'éditeur
  (`ExposedDropdownMenuBox` parmi les 8 de `EDITOR_COLOR_SCHEMES` + sentinelle
  "material"), police (parmi les 4 de `EDITOR_FONTS`), langue. **i18n FR/EN via
  `java.util.ResourceBundle`** (`i18n/Strings.kt` + `src/main/resources/i18n/
  Messages_{fr,en}.properties`) — confirmé comme le mécanisme le plus adapté à Compose
  Desktop, conforme à la suggestion de PLAN.md section 6 : mécanisme standard du JDK
  (zéro dépendance ajoutée), les fichiers `.properties` sont automatiquement inclus
  dans le jar/la distribution Gradle (vérifié : présents dans le jar `:app` ET dans le
  jar de la distribution native créée par `:app:createDistributable`), lus en UTF-8 par
  défaut depuis le JDK 9. `Strings.currentLocale` est un état Compose
  (`mutableStateOf`) : tout composable appelant `tr(...)` recompose automatiquement au
  changement de langue, sans mécanisme de recréation d'activité façon
  `AppCompatDelegate` (spécifique Android, sans équivalent ici). Appliqué aux 3 écrans
  du round 1 (`RepositoryPickerScreen`/`BrowserScreen`/`EditorScreen`) en plus des 5
  nouveaux écrans — plus un seul littéral français en dur dans le code Kotlin. 5 tests
  JVM (`StringsTest.kt`, chargement/bascule de langue/substitution de gabarit/repli sur
  clé manquante) — `mutableStateOf` fonctionne normalement en JUnit pur (pas de
  contexte de composition requis pour lire/écrire un `MutableState`, juste pas de
  recomposition observée, non pertinent en test).
- **Rounds ultérieurs non prioritaires, faits quand même (temps disponible)** :
  - **Undo/redo dédié** : `EditorUndoStack` (déjà porté/testé round 1) câblé dans
    `EditorScreen` — boutons dans la barre d'appli, pile réinitialisée à chaque
    ouverture de note.
  - **Cases à cocher interactives dans l'aperçu** : `Txt2TagsChecklist` (déjà porté/
    testé round 1) câblé — tap sur une case dans `PreviewContent` bascule l'état via
    `Txt2TagsChecklist.toggle`, en reprenant la même technique qu'Android round 32
    (deux parcours séparés garantis dans le même ordre — `assignIndices` sur l'AST en
    profondeur, `toggle` sur le texte source ligne par ligne — via `IdentityHashMap`,
    calculé une seule fois par `remember(blocks)`, jamais pendant la composition de la
    `LazyColumn`).
  - **Garde-fou "enregistrer avant de quitter"** (gap noté Phase 2) : câblé à DEUX
    niveaux distincts. (1) Navigation INTERNE à l'application —
    `EditorScreen.requestLeave`, généralisé à toute sortie de l'éditeur avec des
    modifications non enregistrées (bouton retour, suivre un lien Zettelkasten en
    aperçu, ouvrir une note depuis le panneau de backlinks), pas seulement le bouton
    retour — même généralisation qu'Android round 19. (2) Fermeture de la FENÊTRE
    (croix système/Alt+F4) — `ZetteliumApp` reçoit désormais son `ZetteliumAppState` en
    paramètre au lieu de le créer via un `remember` interne, pour que `Main.kt` puisse
    lire `state.hasUnsavedChanges`/appeler `state.saveCurrentEditor` (enregistré/
    désenregistré par `EditorScreen` via `LaunchedEffect(dirty)`/`DisposableEffect`) et
    intercepter `onCloseRequest` avec la même boîte de dialogue à 3 choix (enregistrer
    et quitter / ne pas enregistrer / annuler).
- **Décision non prévue par PLAN.md, prise cette session** : les fenêtres modales
  (sélecteur de lien, panneau de backlinks, navigateur de tags) utilisent
  `androidx.compose.ui.window.Dialog`, PAS `ModalBottomSheet` façon Android — une
  feuille qui glisse depuis le bas de l'écran ne correspond à aucune convention desktop
  usuelle ; `Dialog` est le mécanisme cross-platform standard de Compose pour un panneau
  modal, et s'harmonise avec le `JFileChooser` déjà utilisé par `RepositoryPickerScreen`
  pour un besoin similaire (une action qui interrompt temporairement le flux principal).
- **Vérifié par compilation/tests réels** (même limite Skiko/Xvfb qu'au round 1, rendu
  visuel jamais vérifié) :
  - `./gradlew :app:compileKotlin` → `BUILD SUCCESSFUL` (uniquement des avertissements
    de dépréciation d'icônes Material — `Icons.Filled.ArrowBack`/`Undo`/`Redo`/
    `NoteAdd`/`Label`, sans gravité, déjà présents au round 1 pour les deux premiers).
  - `./gradlew :app:test` → `BUILD SUCCESSFUL`, **229/229 tests JVM passent** (205 du
    round 1 + 24 nouveaux : 10 `SyntaxHighlightingTest`, 5 `IndexerTest`
    (`searchByContent`/`tagCounts`/`indexRepository`), 5 `StringsTest`, 4
    `LinkRepairTest`).
  - `./gradlew build` → `BUILD SUCCESSFUL`.
  - `./gradlew :app:createDistributable` → `BUILD SUCCESSFUL`, distribution native
    régénérée avec succès ; vérifié explicitement que les fichiers `.properties` i18n
    sont bien inclus dans le jar de la distribution (`unzip -l` sur le jar sous
    `app/build/compose/binaries/main/app/.../lib/app/*.jar`), pas seulement dans le jar
    `:app` de développement.
- **Non vérifié — même limite qu'au round 1** : rendu graphique réel (Skiko échoue dans
  le Xvfb sandboxé de cet environnement). Concrètement pour ce round : le rendu visuel
  de la coloration syntaxique, de l'aperçu (y compris les images), des fenêtres modales
  `Dialog`, et le comportement réel du `BasicTextField`/`VisualTransformation` au
  clavier (pas seulement sa logique de span, vérifiée en JVM) — à tester par
  l'utilisateur sur son poste réel.
- **Gaps encore ouverts après ce round** (détail PLAN.md section 5) : chiffrement de
  note dans l'UI, greffons JS, détection de modification externe, favoris, raccourcis
  d'application, bascule clair/sombre au niveau application (les palettes de
  `EditorColorSchemes.kt` sont câblées mais toujours dans leur variante foncée, jamais
  la variante `Alt` claire — `Main.kt` n'a pas de détection `isSystemInDarkTheme()`).


## Étude de faisabilité (2026-08-03) — légèreté native vs web

Question posée par l'utilisateur avant toute décision de portage : une version native
serait-elle plus légère qu'une version web (`zettelium-web` dans un navigateur) ? Mesures
réalisées dans le même environnement sandbox (Xvfb, pas la machine réelle de
l'utilisateur — des ordres de grandeur, pas des valeurs exactes à reproduire telles
quelles) :

| Scénario | RSS mesuré |
|---|---|
| Chrome, fenêtre vide (`about:blank`), profil neuf | ~950 Mo |
| Chrome + `zettelium.html` (zettelium-web) chargé | ~1060 Mo |
| → coût marginal réel de l'appli web elle-même | **~110 Mo** |
| JVM + Swing, fenêtre minimale (plancher JVM pur) | ~75 Mo |
| JVM + runtime Compose Desktop chargé (Skiko, Material...), avant rendu d'une fenêtre | ~200 Mo |

**Conclusion** : un vrai Compose Desktop serait probablement *plus léger* que la version
web, et nettement — pas parce que la JVM serait intrinsèquement légère, mais parce que
Chrome paie un coût fixe énorme (~950 Mo) rien que pour exister (processus GPU, zygotes,
service réseau, service de stockage), alors que Compose Desktop n'a qu'un seul processus
JVM. Cette mesure ne pouvait pas non plus faire réellement peindre une fenêtre Compose
dans cet environnement (même limite que confirmée au round 1 ci-dessus) — le chiffre de
~200 Mo restait donc "bibliothèques chargées en mémoire", sans fenêtre réellement rendue.
Avec l'UI réelle de l'éditeur ajoutée par-dessus, prévoir plutôt 250-350 Mo en usage
réel — qui resterait de toute façon largement sous la barre du Go de Chrome.

**Piège Gradle rencontré pendant la mesure** (revérifié valide au round 1) : le binaire
`gradle` système est une antiquité (Gradle 4.4.1, incompatible avec le plugin Compose/
Kotlin modernes) — utiliser plutôt un Gradle 8.x déjà en cache
(`~/.gradle/wrapper/dists/gradle-8.14.3-all/*/gradle-8.14.3/bin/gradle`) ou le `./gradlew`
de ce projet (déjà généré depuis le round 1).

**Round 3 (2026-08-24, même journée) — détection de modification externe, thème
clair/sombre, favoris** : l'utilisateur a confirmé pour la première fois que le binaire
tourne réellement et bien sur sa vraie machine ("oui tout fonctionne bien") après le
round 2, puis a demandé de continuer. Round lancé avec une liste de 5 gaps par ordre de
priorité (PLAN.md section 5 d'alors) : détection de conflit externe, thème clair/sombre,
favoris, évaluation GraalJS, raccourcis d'application. **Interrompu après le gap 2**
(limite de dépenses mensuelle du compte utilisateur, l'agent en tâche de fond a échoué à
mi-parcours du gap 3) — les gaps 4 (GraalJS) et 5 (raccourcis) n'ont pas été atteints,
toujours ouverts (voir PLAN.md section 5).

- **Détection de modification externe** (`data/storage/ExternalChangeDetector.kt`,
  fonction pure testée — `ExternalChangeDetectorTest.kt`) : porte l'esprit
  d'`EditorViewModel.checkForExternalChanges`/`save` (Android, round 5 de son CLAUDE.md)
  — arbre de décision pur sur des mtimes (`NONE`/`SILENT_RELOAD`/`CONFLICT`), sans lecture
  disque elle-même (c'est `EditorScreen` qui lit `file.lastModified()` et lui fournit les
  valeurs). Câblé dans `EditorScreen.kt` à deux points : avant chaque sauvegarde manuelle,
  et un contrôle en tâche de fond (voir le fichier pour le détail du déclenchement, pas
  d'équivalent `ON_RESUME` Android sur desktop). Dialogue à 3 choix (Écraser/Recharger/
  Annuler) comme Android ; un conflit explicitement écarté par l'utilisateur
  (`ignoredExternalMtime`) n'est pas re-signalé tant que le disque ne change pas à
  nouveau, pour éviter une boucle de notification.
- **Bascule clair/sombre au niveau application** (`ui/ZetteliumTheme.kt`,
  `resolveDarkThemeFor` pur testé — `ZetteliumThemeTest.kt`) : porte la palette de repli
  ambre/carte à fiches de `zettelium-android/ui/theme/ZetteliumTheme.kt` (mêmes valeurs
  hexadécimales), sans la variante Material You dynamique (spécifique Android 12+, sans
  équivalent JVM desktop). Nouveau réglage Système/Clair/Sombre dans `SettingsScreen.kt`
  (`AppConfigState.themeMode`) ; `Main.kt` utilise désormais `ZetteliumTheme(themeMode =
  ...)` au lieu du `MaterialTheme { ... }` toujours clair d'avant ce round.
- **Favoris** (`data/storage/NoteFavoritesStore.kt`, objet pur testé —
  `NoteFavoritesStoreTest.kt`, terminé par l'agent principal après l'interruption de la
  tâche de fond) : **déviation délibérée par rapport à Android** — pas de magasin
  `SharedPreferences`/export JSON séparé (`NoteFavoritesStore.kt` Android, round 28) : ce
  port n'a qu'UN SEUL mécanisme de config locale (`AppConfigState`/`AppConfig.kt`, déjà le
  même fichier `.ini` que le registre de dépôts), donc `AppConfigState.favorites` (`Set
  <String>`, clé `"repositoryId\tpath"`) y vit directement plutôt que de dupliquer un
  mécanisme de persistance pour ce seul besoin. Câblé dans `BrowserScreen.kt` : icône
  étoile (pleine/contour) par note, cliquable, bascule via `ZetteliumAppState
  .toggleFavorite`. **Pas de `rekey`** (transfert de clé au renommage/déplacement,
  présent côté Android) : ce port n'a actuellement aucune opération de renommage/
  déplacement de note — gap noté dans PLAN.md section 5 pour le jour où cette
  fonctionnalité existera.

`./gradlew compileKotlin test` passe (247/247 tests, +7 par rapport au round 2 — 3 pour
`NoteFavoritesStoreTest`, le reste pour `ExternalChangeDetectorTest`/`ZetteliumThemeTest`
comptés au round 3). **Non vérifié visuellement** dans cet environnement (même limite
Skiko/Xvfb que les rounds précédents) — mais l'utilisateur a confirmé le fonctionnement
réel du round 2 sur sa machine avant que ce round ne démarre, première validation
fonctionnelle indépendante de tout ce qui a été construit jusqu'ici.

**Round 4 (2026-08-24, même journée) — audit de fidélité UX/fonctionnelle vs Android +
comblement des gaps Majeur/Moyen prioritaires**. Demande explicite de l'utilisateur :
*"Vérifie comment c'est implémenté sur android, car il y a encore des différences, je
souhaite que l'app soit la plus proche du modèle android qui fonctionne bien"*. Méthode
imitée de `zettelium-web/CLAUDE.md` round 8 (gap audit) : 3 agents en parallèle ont
comparé chaque écran desktop au VRAI code source Android (pas la mémoire), plus
vérification directe par grep/lecture de l'agent principal. Résultat complet dans
`PLAN.md` section 7 (nouvelle) — ici, le résumé de ce qui a été comblé.

- **Constat central de l'audit** : plusieurs modules Android portés à l'identique et
  testés à 100 % (`EditorFormatting`, `SExprEval`/`RpnEval`/`InfixEval`/`MathExprEval`,
  `EditorFormatting.continueListOnNewline`, `FileRepositoryAccess.createBackup`/
  `.listBackupsFor`, `Repository.colorTag`/`ZetteliumAppState.setColorTag`) n'avaient
  **jamais été appelés depuis l'UI** — confirmé par grep systématique, pas une
  supposition. Le round a donc consisté surtout à CÂBLER de la logique déjà correcte,
  pas à la réécrire.
- **Opérations de fichier sur une note** (gap Majeur : totalement absentes avant ce
  round, contrairement à Android) : `FileRepositoryAccess.kt` gagne `renameNote`/
  `deleteNote`/`duplicateNote`/`moveNote` (`java.io.File` direct — `renameTo` intra-
  dossier, copie+suppression inter-dossier/dépôt pour rester robuste entre systèmes de
  fichiers distincts, même raisonnement qu'Android bien que la contrainte SAF elle-même
  ne s'applique pas ici) + `ensureExtension` rendu public (partagé avec la création).
  `ZetteliumAppState` gagne `onNoteRenamed`/`onNoteDeleted`/`onNoteMoved`/
  `onNoteDuplicated` (réconciliation index + favoris, jamais d'E/S) et
  `renameRepository`. `NoteFavoritesStore.rekey` (gap PLAN.md section 5 explicitement
  noté "à ajouter le jour où...") ajouté et câblé. Côté UI (`BrowserScreen.kt`) : menu
  "⋮" par ligne de note (Renommer/Déplacer/Dupliquer/Supprimer) — mécanisme desktop
  idiomatique choisi à la place du "clic long" Android, qui n'a pas d'équivalent
  desktop naturel ; confirmation avant suppression (`AlertDialog`) ; `MoveNoteDialog.kt`
  (nouveau, sélecteur dépôt + navigation sous-dossiers, port fonctionnel de
  `MoveNoteDialog.kt` Android round 14). 11 tests JVM sur fichiers temporaires
  (`FileRepositoryAccessTest.kt`) + 3 tests `NoteFavoritesStoreTest.rekey`.
- **Menu "Mise en forme" de l'éditeur** (gap Majeur : `EditorFormatting.kt` porté/testé
  round 1, zéro appel confirmé par grep avant ce round) : nouveau bouton `TextFields`
  dans la barre d'appli de `EditorScreen.kt` ouvrant un `DropdownMenu` — Titre 1/2/3
  (`toggleHeading`), Gras/Italique/Souligné/Barré (`wrapInline`, marqueurs `**`/`//`/
  `__`/`--`), Commentaire (`toggleLinePrefix("% ")`), Liste/Case à cocher
  (`toggleLinePrefix("- ")`/`("- [ ] ")`), Indenter/Désindenter (`indentListLines`/
  `dedentListLines`), Date (`LocalDate.now()`), **Suivre le lien** (`ZettelkastenLinks
  .linkAt` sur la sélection courante, entrée conditionnelle en tête de menu comme
  Android round 19), **Aller à l'ID** (`ZettelkastenLinks.findBodyIdOccurrence`, gap
  Moyen comblé au passage — coût marginal nul, module déjà porté/testé), **Évaluer**
  (visible seulement si la sélection n'est pas vide, comme Android round 30).
- **Évaluation de calcul câblée** (gap Majeur : `SExprEval`/`RpnEval`/`InfixEval`/
  `MathExprEval` portés/testés round 1, zéro appel confirmé par grep) :
  `EditorScreen.evaluateSelection` appelle `MathExprEval.evaluate`/`.formatResult` sur
  la sélection courante, remplace le texte en cas de succès, affiche le message d'erreur
  sous la barre d'appli en cas d'échec (pas de composant Snackbar dans ce projet).
- **Continuation de liste à l'Entrée câblée** (gap Majeur : `continueListOnNewline`
  porté/testé round 1, jamais appelé) : `EditorScreen.updateContent` détecte une frappe
  Entrée ISOLÉE (un seul `"\n"` ajouté, jamais un collage multi-lignes — même précaution
  qu'Android `TextWatcher.onTextChanged` `before==0 && count==1`) et applique la
  continuation avant de committer le nouveau texte.
- **Sauvegarde/restauration horodatée câblées dans l'éditeur** (gap Majeur :
  `FileRepositoryAccess.createBackup`/`.listBackupsFor` corrects depuis le round 1,
  zéro appelant confirmé par grep) : nouveau bouton `History` + menu (Créer une
  sauvegarde / Restaurer une sauvegarde) dans `EditorScreen.kt`, `BackupRestoreDialog.kt`
  (nouveau, liste triée par date). Restaurer charge le contenu COMME UNE FRAPPE NORMALE
  (`applyNewText` : dirty + pile annuler/rétablir), jamais un écrasement direct du
  fichier — même précaution qu'Android round 17.
- **Couleur de dépôt réglable + renommer un dépôt** (gap Moyen : `Repository.colorTag`/
  `ZetteliumAppState.setColorTag` existaient sans aucun point d'entrée UI) :
  `ColorPickerDialog.kt` (nouveau, `RepositoryColorPickerDialog` — palette fixe de 8
  teintes + "aucune", même esprit que `RepositoryColorTag.kt` Android, PAS la roue
  teinte/saturation Android réservée aux thèmes d'éditeur personnalisés, hors périmètre
  ici) câblée sur la pastille de couleur (désormais cliquable) de `RepositoryPickerScreen
  .kt` ; bouton crayon à côté de "Supprimer" pour renommer le dépôt.
- **Réglage "tri des notes" corrigé — c'était un réglage MORT** (bug trouvé par l'audit,
  pas juste un gap) : `AppConfigState.noteSortOrder` était lu/modifiable dans
  `SettingsScreen` depuis le round 2 mais **jamais consulté** par
  `FileRepositoryAccess.listChildren`, qui triait toujours dossiers-puis-alphabétique
  sans exception. `listChildren` accepte désormais un paramètre `sortOrder` (dossiers
  toujours alphabétiques entre eux, fichiers selon `"name"`/`"modified"` — date
  décroissante, plus récent en premier), `BrowserScreen` le lui passe.
- **Date de dernière modification affichée** dans `BrowserScreen` (gap Moyen, Android
  l'a depuis son round 8/9) — `File.lastModified()` déjà disponible sans coût
  supplémentaire, formaté via `DateFormat.getDateTimeInstance` localisé (une instance
  mémoïsée par composition, pas reconstruite par ligne).
- **Taille de police/marges/interligne de l'éditeur réglables** (gap Majeur : desktop ne
  proposait QUE la famille de police, taille figée en dur à `bodyLarge.fontSize`, aucun
  réglage de marge/interligne nulle part dans le code, confirmé par grep) :
  `AppConfigState` gagne `editorFontSize`/`editorMarginHorizontal`/
  `editorMarginVertical`/`editorLineSpacing` (persistés en `.ini`, exportés dans
  `zettelium.ini` durable), `SettingsScreen.kt` gagne un `FloatStepperRow` privé
  (saisie numérique directe dans un `OutlinedTextField` + boutons +/-, même esprit
  qu'Android round 23 `IntStepperRow`/`FloatStepperRow`) pour les 4 valeurs.
  `EditorScreen.kt` applique `config.editorFontSize.sp`/`(fontSize×lineSpacing).sp`/
  marges au `BasicTextField` (padding horizontal/vertical au lieu du `8.dp` fixe).
- **Ordre des sections de `SettingsScreen` réaligné sur Android round 23** (Thème
  [mode clair/sombre + palette d'éditeur, désormais REGROUPÉS en une seule section comme
  Android — desktop les scindait en deux avant ce round] → Éditeur [police/taille/
  marges/interligne] → Langue → Fichiers → Zettelkasten). "Tri des notes" n'a pas
  d'équivalent dans le `SettingsScreen` Android (réglage du navigateur là-bas) — gardé
  en fin de liste plutôt que déplacé dans `BrowserScreen`, non demandé cette session.
- **Gaps identifiés par l'audit mais NON comblés ce round** (voir PLAN.md section 5
  pour le détail et la raison précise de chaque report) : table des matières (TOC) non
  exposée dans l'UI (`Txt2TagsToc.kt` porté mais aucun panneau, plus gros morceau Moyen
  restant), création/édition de thème de couleurs d'éditeur personnalisé, sauvegarde
  automatique (autosave), indicateur de correspondance motif/format d'ID, indicateur de
  chargement pendant "réparer les liens" — tous priorisés APRÈS les gaps Majeur ci-
  dessus, conformément à la consigne explicite de l'utilisateur ("priorise ce qui
  manque complètement à une fonctionnalité déjà existante... avant le polish visuel").
  GraalJS et raccourcis d'application (étape 3 du round, "si le temps le permet") : pas
  atteints, tout le temps du round a été consommé par l'audit + les gaps Majeur/Moyen
  ci-dessus.
- **Vérifié par compilation/tests réels** (même limite Skiko/Xvfb qu'aux rounds
  précédents, rendu visuel jamais vérifié) : `./gradlew :app:compileKotlin` → `BUILD
  SUCCESSFUL` après chaque changement significatif (vérifié en continu, pas seulement en
  fin de round) ; `./gradlew :app:test` → `BUILD SUCCESSFUL`, **261/261 tests JVM
  passent** (247 du round 3 + 14 nouveaux : 11 `FileRepositoryAccessTest` — rename/
  delete/duplicate/move sur de vrais fichiers temporaires, 3 `NoteFavoritesStoreTest
  .rekey`) ; `./gradlew build` → `BUILD SUCCESSFUL` ; `./gradlew :app:createDistributable`
  → `BUILD SUCCESSFUL`, distribution native régénérée avec succès. Aucune régression
  détectée sur les 247 tests préexistants.
- **Non vérifié — même limite qu'aux rounds précédents** : rendu graphique réel (Skiko
  échoue dans le Xvfb sandboxé de cet environnement) — en particulier le menu "⋮" par
  ligne de note, le menu "Mise en forme", les nouveaux dialogues (`MoveNoteDialog`,
  `ColorPickerDialog`, `BackupRestoreDialog`), et le rendu des nouveaux réglages
  numériques (`FloatStepperRow`) — à tester par l'utilisateur sur son poste réel.

**Round 5 (2026-08-24, même journée, après la limite de dépenses levée) — trois retours
directs de l'utilisateur après usage réel de l'appli** : contrairement au round 4 (audit
systématique de ma propre initiative), ce round répond à une liste concrète fournie par
l'utilisateur après avoir manipulé le binaire round 4 sur sa machine : *"il manque encore
trier les notes par nom ou dernière modif, [...] il y a maintenant un menu 3 points sous
android, où on peut modifier le nom du dépôt, réparer les liens et inclure ou pas
l'extension dans les liens. On peut aussi définir des couleurs"*. Vérifié en lisant le
vrai `BrowserScreen.kt`/`RepositoryPickerScreen.kt`/`RepositoryColorTag.kt` Android
(pas supposé) avant de coder — traité directement dans la conversation principale, pas
délégué à un agent en tâche de fond (portée assez contenue pour ne pas justifier le coût
d'un nouvel agent après l'expérience du round 3 interrompu).

- **Tri des notes exposé dans la barre d'outils du navigateur** : Android a TOUJOURS eu
  ce contrôle à deux endroits (icône Trier + menu déroulant Nom/Dernière modification
  avec coche sur l'entrée active, dans `BrowserScreen`, ET le même réglage dans
  `SettingsScreen`) — desktop n'avait que le second depuis le round 4 (qui avait rendu le
  réglage *effectif* mais pas ajouté ce raccourci). Ajouté : `IconButton` +
  `Icons.AutoMirrored.Filled.Sort` + `DropdownMenu` (2 entrées, coche `Icons.Filled.Check`
  sur l'entrée active), écrit directement dans `state.config.noteSortOrder` via
  `state.updateConfig` (persiste + `refresh()` immédiat).
- **Options du dépôt consolidées** (`RepositoryOptionsDialog`, nouvelle fonction privée
  dans `BrowserScreen.kt`, porte fidèlement `RepositoryOptionsDialog` d'Android au même
  fichier) : un seul bouton "⋮" (`Icons.Filled.MoreVert`) dans la barre d'appli du
  navigateur ouvre un dialogue avec — champ nom + icône disquette (renommer le dépôt,
  déplacé ici depuis `RepositoryPickerScreen`, qui garde AUSSI son propre contrôle de
  renommage en plus, une commodité desktop qu'Android n'a pas mais qui ne fait de mal à
  rien), séparateur, ligne "réparer les liens" avec `CircularProgressIndicator` pendant
  l'exécution (désormais asynchrone via `rememberCoroutineScope().launch { withContext
  (Dispatchers.IO) { ... } }`, alors que l'appel round 4 était synchrone sur le thread
  UI — comble au passage le gap "pas d'indicateur de chargement" identifié par l'audit
  round 4), séparateur, `Switch` "Inclure l'extension dans les liens" avec texte
  descriptif (`Repository.includeExtensionInLinks`, un CHAMP DE DONNÉES qui existait
  depuis le round 1 — porté dès le modèle de données initial — mais qui n'avait jamais eu
  la moindre UI pour le modifier avant ce round ; ni l'audit round 4 ni les rounds
  précédents ne l'avaient remarqué, trouvé seulement en lisant le vrai
  `BrowserScreen.kt` Android ligne par ligne pour cette demande). Remplace l'icône clé à
  molette (`Icons.Filled.Build`) qui n'exposait QUE la réparation de liens, comme Android
  l'a fait lui-même à son propre round 4 ("mettre l'option à l'extrême droite", retour
  utilisateur Android déjà documenté dans son CLAUDE.md).
- **Palette de couleurs de dépôt corrigée pour matcher Android exactement** :
  `REPOSITORY_COLOR_SWATCHES` (`ColorPickerDialog.kt`, ajouté au round 4) utilisait 8
  teintes Material 500 standard (`#F44336`, `#FF9800`, ...) — visuellement dans le même
  esprit que les 8 teintes RÉELLES d'Android (`#E57373`, `#F0A868`, ... — des tons plus
  doux, `RepositoryColorTag.kt`) mais avec des valeurs hexadécimales différentes. Un
  dépôt partagé entre les deux ports afficherait donc une couleur différente selon la
  plateforme utilisée pour la régler. Corrigé en copiant les 8 valeurs exactes d'Android.
  Trouvé en comparant directement les deux fichiers `RepositoryColorTag.kt`, pas en se
  contentant de vérifier que "un sélecteur de couleur existe des deux côtés".

`./gradlew compileKotlin test` → `BUILD SUCCESSFUL`, **261/261 tests JVM inchangés**
(aucun test nouveau — ce round ne touche que du câblage UI Compose/DropdownMenu/Dialog,
pas de nouvelle logique pure testable en JVM, même raisonnement que les rounds UI-only
précédents) ; `./gradlew build` → `BUILD SUCCESSFUL`. **Non vérifié visuellement** — même
limite Skiko/Xvfb que tous les rounds précédents.

**Round 6 (2026-08-31) — répercuter les derniers changements Android (rounds 42-47) +
correctif de rendu des titres + barre d'appli de l'éditeur alignée sur Android**. Trois
demandes explicites dans le même message : continuer le portage en répercutant les
derniers changements côté `zettelium-android` (`HISTORY.md`, désormais au round 47, contre
un desktop resté au round 5) ; corriger un bug de rendu où les titres txt2tags de niveau
supérieur (moins de `=`, censés être les PLUS gros) s'affichaient plus petits que des
titres de niveau inférieur ; et aligner la barre d'appli de `EditorScreen` sur la structure
actuelle d'Android (icônes TOC/backlinks/aperçu/enregistrer + un seul menu "⋮" pour le
reste), desktop ayant gardé "l'ancien menu" (une rangée d'icônes toutes visibles en
permanence, jamais consolidée).

- **Cause du bug de taille des titres, trouvée par raisonnement (pas par rendu visuel,
  toujours impossible dans cet environnement — voir limite Skiko/Xvfb ci-dessous)** :
  la table niveau→proportion (`SyntaxHighlighting.headingSizeProportion`,
  niveau 1 → `1.5em` le plus gros, décroissant) était déjà dans le bon ordre, IDENTIQUE à
  celui d'Android (`1.8f`→`1.0f`) — vérifié en relisant les DEUX fichiers, la régression
  n'était pas là. La vraie cause : un `BasicTextField` Compose Desktop applique une
  `lineHeight` ABSOLUE et UNIFORME à TOUTES ses lignes, calculée UNE SEULE FOIS depuis la
  taille de police de BASE du `TextStyle` (`config.editorFontSize * config.editorLineSpacing`,
  ex. `16sp` avec le réglage par défaut `editorLineSpacing = 1.0`) — contrairement à un
  `TextView` Android natif (`RelativeSizeSpan`), qui agrandit sa PROPRE hauteur de ligne à
  la volée pour chaque ligne selon son plus grand span. Un titre de niveau 1 rendu à
  `1.5em` (= 24sp) se retrouvait donc contraint dans une boîte de ligne de seulement 16sp
  de haut — Skia compresse/chevauche le glyphe surdimensionné dans cet espace trop court,
  ce qui le fait paraître plus petit/tassé qu'un titre de niveau 3 (`1.2em` = 19,2sp,
  beaucoup plus proche de la boîte de 16sp, donc bien moins affecté) : EXACTEMENT le
  symptôme rapporté, sans qu'aucune valeur de la table elle-même soit inversée. Corrigé par
  un plancher dynamique : `SyntaxHighlighting.maxHeadingSizeProportion(text)` (nouvelle
  fonction pure, testée) renvoie la plus grande proportion de titre RÉELLEMENT présente
  dans la note (`1f` s'il n'y en a aucune), et `EditorScreen` calcule désormais
  `lineHeight = editorFontSize * maxOf(editorLineSpacing, headingSizeMultiplier)` — ne
  change RIEN quand il n'y a aucun titre ou que `editorLineSpacing` est déjà assez généreux
  (comportement identique à avant ce round), mais ne laisse plus jamais la boîte de ligne
  être plus courte que le plus gros titre de la note. 2 tests JVM
  (`SyntaxHighlightingTest`, absence de titre -> `1f`, titre de niveau 1 après un titre de
  niveau 3 -> `1.5f` malgré l'ordre d'apparition dans le texte).
- **Barre d'appli de `EditorScreen` restructurée pour matcher Android à l'identique** :
  icônes TOC (`Icons.AutoMirrored.Filled.Toc`, désactivée si aucun titre)/backlinks (avec
  `BadgedBox` affichant le compte, calcul désormais hissé en haut du composable au lieu de
  seulement à l'ouverture du panneau)/aperçu/enregistrer directement visibles, PUIS un seul
  bouton "⋮" ouvrant un `DropdownMenu` qui reprend TOUT le reste dans le même ordre
  qu'Android : suivre le lien (conditionnel), annuler/rétablir, rechercher, insérer ID/
  insérer lien, aller à l'ID, PUIS les items de mise en forme (titres 1-3/gras/italique/
  souligné/barré/commentaire/liste/case à cocher/indenter/désindenter/date/évaluer si
  sélection — spécifiques à ce port, substituent le menu contextuel de sélection natif
  d'Android, absent de Compose Desktop, déjà établi round 4), PUIS créer/restaurer une
  sauvegarde. Remplace l'ancienne rangée où Annuler/Rétablir/Rechercher/Insérer ID/Insérer
  lien/Mise en forme/Sauvegardes étaient TOUTES des icônes séparées visibles en permanence
  — c'était "l'ancien menu" que l'utilisateur a signalé comme non aligné sur Android.
- **Table des matières enfin exposée dans l'UI** (`TocPanel.kt`, nouveau — gap Moyen ouvert
  depuis le round 4 : `Txt2TagsToc.kt` était porté/testé dès le round 1 mais sans aucun
  panneau) : fenêtre modale (`Dialog`, même convention que `BacklinksPanel`/
  `TagBrowserPanel`), une entrée par titre indentée selon son niveau, `onSelect` reçoit
  l'INDEX (pas l'entrée) — `EditorScreen.navigateToToc` en a besoin pour retrouver le bloc
  `Heading` correspondant via `headingBlockIndices` (même correspondance 1-pour-1 par
  construction qu'Android) et faire défiler l'aperçu jusqu'à lui (`previewListState`,
  désormais hissé au lieu d'un `rememberLazyListState()` interne à `PreviewContent`), ou
  place directement le curseur en édition.
- **Mode aperçu rendu GLOBAL, pas par note** (`AppConfigState.previewModeEnabled`, gap
  Android round 44 comblé : retour utilisateur Android "le mode prévisualisation devrait
  rester fixe même lorsqu'on change de page ou de note, il faut la décocher
  explicitement"). Desktop avait exactement le même bug depuis le round 1
  (`remember(screen.relativePath) { mutableStateOf(false) }`, réinitialisé à chaque note) —
  jamais remonté par l'utilisateur desktop lui-même, trouvé en portant ce round Android.
  Persisté dans le même `.ini` que le reste des réglages (`AppConfig`), pas exporté dans
  `DurableConfigStore` (enjeu de durabilité mineur, même choix qu'Android).
- **Écriture de note rendue atomique** (`FileRepositoryAccess.writeNote`, inspiré d'Android
  round 42 — "qu'est-ce qui me prouve que c'est sécurisé ?" appliqué ici à la durabilité de
  l'écriture, pas au chiffrement) : écrit d'abord le contenu intégralement dans un fichier
  temporaire NEUF du MÊME dossier (`File.createTempFile`, donc nécessairement le même
  système de fichiers), puis `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)` remplace le
  fichier cible EN PLACE en une seule opération atomique — repli non-atomique
  (`AtomicMoveNotSupportedException` capturée) sur un système de fichiers qui ne le
  supporte pas, toujours strictement mieux que l'ancien `file.writeText` direct (contenu
  déjà entièrement sur disque avant tout remplacement). **En mieux qu'Android** : ce
  dernier ne peut pas atteindre cette même atomicité (contrainte SAF, deux documents
  distincts ne peuvent pas fusionner sous un seul ID stable — voir HISTORY.md Android
  round 42) — `java.io.File` direct n'a pas cette limite. 2 tests JVM
  (`FileRepositoryAccessTest`, écriture initiale + remplacement sans fichier temporaire
  résiduel).
- **Confirmation avant de retirer un dépôt** (`RepositoryPickerScreen`, gap Android round
  43 comblé : un tap malencontreux sur l'icône ne retirait auparavant AUCUNE confirmation,
  même bug exact que le round 43 d'Android avant son propre correctif) — `AlertDialog`
  précisant explicitement que seul le lien vers le dossier est retiré, jamais son contenu
  réel (même distinction qu'Android).
- **`#tag` cliquable en aperçu** (gap Android round 45 comblé) : nouveau type `HashTag`
  dans l'AST (`Txt2TagsAst.kt`), reconnu par `Txt2TagsInline.findEarliest` via une nouvelle
  regex `Txt2TagsRegexes.hashTag` — PARTAGÉE avec `TagExtractor.extract` (qui avait sa
  propre copie privée identique jusqu'ici, remplacée par la regex partagée) pour ne jamais
  afficher un tag cliquable qui listerait des résultats différents de ce qui est indexé,
  même raisonnement qu'Android. Rendu en aperçu (`PreviewScreen.appendInlines`) : même
  traitement visuel qu'un lien Zettelkasten (couleur de lien + soulignement), annotation de
  chaîne dédiée (`HASH_TAG_TAG`) distincte de `ZK_LINK_TAG`. `onOpenTag`, nouveau
  paramètre, threadé à travers `PreviewContent`/`InlineText`/`BlockView`/`ListNodeView`/
  `DefinitionListView`/`TableView` (même pattern que `onOpenZkLink` déjà en place) —
  navigue vers `SearchScreen` en mode #Tag pré-rempli (`Screen.Search` gagne
  `initialMode`/`initialQuery`), via `requestLeave` comme un lien Zettelkasten. **Bug
  latent guetté en ajoutant `HashTag` au type scellé `Inline`, comme Android l'avait
  découvert à son propre round 45** : les deux `when` exhaustifs préexistants
  (`Txt2TagsSummary.plainText`, `PreviewScreen.appendInlines`) n'ont PAS de branche `else`
  — branche `is HashTag -> append("#" + inline.name)` ajoutée aux deux AVANT de compiler,
  pas après un warning ignoré. 5 tests JVM (`Txt2TagsInlineTest` : tag mêlé à du texte,
  précédé d'un caractère de mot non reconnu, `#` seul non reconnu ; `Txt2TagsSummaryTest` :
  `plainText` garde le marqueur `#`).
- **Tri "favoris d'abord" dans la recherche** (gap Android round 45 comblé) : bouton étoile
  (`Icons.Filled.Star`/`StarBorder`) dans la barre d'appli de `SearchScreen`, visible dans
  tous les modes/portées (contrairement à l'icône "parcourir les tags", visible seulement
  en mode #Tag) — tri STABLE (`sortedByDescending`, Kotlin), appliqué après la recherche.
- **Non porté depuis Android round 45/46 (substring/préfixe FTS4), vérifié avant de
  conclure "rien à faire"** : `Indexer.searchByName`/`searchByContent`/`searchByTag`
  scannent déjà par sous-chaîne Kotlin (`.lowercase().contains(q)`) — jamais concernés par
  la limite FTS4 (préfixe seul) qu'Android a dû contourner par deux fois (rounds 41/45/46).
  Confirmé en lisant le vrai code desktop, pas supposé équivalent à Android.
- **Gaps identifiés mais non comblés ce round** (portée non demandée explicitement, voir
  PLAN.md section 5) : réordonnancement des dépôts par glisser-déposer (Android round 44,
  `Repository.order` existe déjà côté desktop mais rien ne le réécrit), renommer une note
  directement depuis le menu "⋮" de l'éditeur (Android l'a, desktop ne l'a que depuis
  `BrowserScreen`), chiffrement de note dans l'UI, greffons JS, raccourcis d'application,
  thème de couleurs d'éditeur personnalisé, autosave — tous déjà notés aux rounds
  précédents, toujours ouverts.

`./gradlew :app:compileKotlin` → `BUILD SUCCESSFUL` (mêmes avertissements de dépréciation
d'icônes qu'aux rounds précédents, sans gravité) ; `./gradlew :app:test` → `BUILD
SUCCESSFUL`, **269/269 tests JVM passent** (261 du round 5 + 8 nouveaux : 3
`Txt2TagsInlineTest` hashtag, 1 `Txt2TagsSummaryTest` hashtag, 2 `SyntaxHighlightingTest`
`maxHeadingSizeProportion`, 2 `FileRepositoryAccessTest` écriture) ; `./gradlew build` →
`BUILD SUCCESSFUL` ; `./gradlew :app:createDistributable` → `BUILD SUCCESSFUL`,
distribution native régénérée avec succès. **Non vérifié visuellement — même limite
Skiko/Xvfb que tous les rounds précédents** : en particulier le correctif de taille des
titres (fondé sur un raisonnement sur le mécanisme de layout Compose, jamais un rendu
observé) et la nouvelle structure de la barre d'appli/`TocPanel` — à confirmer par
l'utilisateur sur son poste réel, en particulier si le correctif de `lineHeight` résout
bien le symptôme rapporté ou seulement une partie de ses causes possibles.

**Round 6bis (2026-08-31, retour immédiat) — mise en forme retirée du menu "⋮", déplacée
vers un vrai menu contextuel de sélection**. Retour utilisateur explicite : *"dans le menu
3 points d'une fiche il n'est pas nécessaire de mettre les règles de formatage comme titre
1 gras italique, ça c'est comme dans la version Android, lorsqu'on fait un clic droit sur
une sélection de texte"*. Le round 6 avait bien remarqué qu'Android sépare ces deux menus
(voir sa doc : mise en forme substituait le menu contextuel de sélection natif d'Android,
"absent de Compose Desktop" d'après le round 4) — mais cette prémisse était fausse : Compose
Desktop **a** un mécanisme équivalent, jamais utilisé jusqu'ici.

- **`androidx.compose.foundation.ContextMenuDataProvider`/`ContextMenuItem`** (confirmés
  présents dans `foundation-desktop-1.7.1.jar` par désassemblage `javap`, aucune dépendance
  à ajouter) : ajoutent des entrées à la volée AU-DESSUS du menu Couper/Copier/Coller natif
  du `BasicTextField` au clic droit — jamais un remplacement, exactement le même principe
  qu'Android (`ActionMode.Callback` qui ADDS ses items au menu système plutôt que de le
  redéfinir, voir `EditorScreen.kt` Android `contextMenuCreateRef`). `EditorScreen.kt`
  (desktop) enveloppe désormais le `BasicTextField` d'édition dans
  `ContextMenuDataProvider(items = { editorContextMenuItems() }) { BasicTextField(...) }` ;
  `editorContextMenuItems()` (nouvelle fonction locale, placée après `redo()` — Kotlin
  n'autorise pas la référence en avant entre fonctions locales d'un même bloc, contrairement
  aux fonctions top-level/de classe, piège rencontré et corrigé pendant ce round) reproduit
  l'ORDRE EXACT du menu contextuel Android (`MENU_ID_*` de son `EditorScreen.kt`) : suivre
  le lien (conditionnel, `ZettelkastenLinks.linkAt` sur la sélection) → titres 1/2/3 → gras/
  italique/souligné/barré → commentaire → liste/case à cocher → indenter/désindenter → date
  → évaluer (conditionnel, sélection non vide). Recalculée à CHAQUE clic droit (le
  paramètre `items` est un simple `() -> List<ContextMenuItem>`, jamais composable — pas de
  `remember` nécessaire, lit déjà l'état le plus frais sans coût de recomposition).
- **Menu "⋮" allégé en conséquence** : ne garde plus que ce qu'Android range lui-même dans
  son propre menu "Plus d'actions" (jamais dans son menu contextuel de sélection) — annuler/
  rétablir, rechercher, insérer ID/insérer lien, aller à l'ID, créer/restaurer une
  sauvegarde. Les 13 `DropdownMenuItem` de mise en forme + "suivre le lien" (14 entrées)
  retirées de ce menu, la logique elle-même (`applyFormatting`/`insertAtCursor`/
  `evaluateSelection`/`EditorFormatting.*`) inchangée, seulement rebranchée sur
  `editorContextMenuItems()`.
- Mêmes libellés i18n réutilisés tels quels (`editor.formatHeading1`, `editor.formatBold`,
  etc.) — un même texte a un sens identique dans les deux menus, aucune nouvelle clé requise.

`./gradlew :app:compileKotlin` → `BUILD SUCCESSFUL` ; `./gradlew :app:test` → `BUILD
SUCCESSFUL`, **269/269 tests JVM inchangés** (câblage UI pur, aucune nouvelle logique
testable en JVM — même raisonnement que les rounds UI-only précédents) ; `./gradlew
:app:createDistributable` → `BUILD SUCCESSFUL`. **Non vérifié visuellement — même limite
Skiko/Xvfb** : en particulier que le clic droit sur une sélection dans le `BasicTextField`
affiche bien Couper/Copier/Coller/Tout sélectionner ET les nouvelles entrées ensemble (pas
seulement l'une ou l'autre) — à confirmer par l'utilisateur sur son poste réel.

**Round 7 (2026-08-31, même journée) — Ctrl+S pour enregistrer + pistes de démarrage à
froid (~12s signalés par l'utilisateur)**. Deux demandes explicites : un raccourci clavier
Ctrl+S manquant (gap "raccourcis d'application" jamais atteint, rounds 3/4 interrompus par
le temps disponible avant de l'atteindre — voir PLAN.md section 5), et un démarrage jugé
lent. Question posée avant d'agir sur le second point (lancement via le binaire natif
`run.sh`/`zettelium-desktop.sh` déjà construit par `createDistributable`, PAS `./gradlew
run` — confirmé par l'utilisateur) : élimine la cause la plus fréquente et la plus facile à
corriger (le surcoût fixe de Gradle, 8-15s à lui seul, sans rapport avec l'appli) avant de
toucher à quoi que ce soit côté JVM.

- **Ctrl+S** : `Main.kt`, paramètre `onKeyEvent` du composable `Window` (existe côté
  Compose Desktop — `androidx.compose.ui.window.Window_desktopKt`, confirmé par
  désassemblage `javap`, aucune dépendance à ajouter). Intercepté au niveau FENÊTRE plutôt
  que dans `EditorScreen` : fonctionne même si le focus clavier n'est pas dans le champ de
  texte (ex. after avoir cliqué un bouton de la barre d'appli), et reste un no-op naturel
  sur les écrans autres que l'éditeur puisque `appState.saveCurrentEditor` (déjà existant,
  utilisé par le garde-fou de fermeture de fenêtre round 2) n'est non nul QUE si un éditeur
  est monté avec des modifications non enregistrées — exactement le même chemin que le
  bouton Enregistrer de la barre d'appli, aucune logique dupliquée. Consomme l'évènement
  (`true`) seulement quand Ctrl+S est effectivement détecté, jamais les autres touches.
- **Démarrage à froid** : deux réglages JVM ajoutés dans `app/build.gradle.kts`
  (`compose.desktop.application.jvmArgs(...)`, confirmé être la bonne portée DSL par
  désassemblage du plugin Gradle Compose — PAS `nativeDistributions`), tous deux vérifiés
  acceptés par le JDK 21 système (`java -XX:... -version`, seul test possible ici — voir
  limite Skiko/Xvfb ci-dessous, jamais un vrai chronométrage de fenêtre) et confirmés
  présents dans le `.cfg` généré par `createDistributable` : `-XX:TieredStopAtLevel=1`
  (JIT C1 seul) et `-XX:+AutoCreateSharedArchive`/`-XX:SharedArchiveFile=...` (Class Data
  Sharing). **Le second a été retiré dans la foulée, voir round 7bis ci-dessous.**
- **Confirmé par l'utilisateur sur son poste réel, retour immédiat** : démarrage passé de
  ~12s à ~5s.

`./gradlew :app:compileKotlin :app:test :app:createDistributable` → `BUILD SUCCESSFUL`,
**269/269 tests JVM inchangés** (câblage UI + réglages de build, aucune nouvelle logique
testable en JVM).

**Round 7bis (2026-08-31, retour immédiat) — `AutoCreateSharedArchive` retiré, confirmé
sans aucun effet**. L'utilisateur a relancé le binaire packagé avec `-Xlog:class+load:time`/
`-Xlog:cds+load:time` pour investiguer les 5s restantes et obtenu, dès `[0.004s]`, sur les
deux commandes : `[warning][cds] -XX:ArchiveClassesAtExit is unsupported when base CDS
archive is not loaded`. Cause vérifiée dans cet environnement (pas seulement déduite du
message) : le runtime jlink produit par ce module
(`app/build/compose/tmp/main/runtime`/`.../lib/runtime` du binaire final, modules réduits à
`java.base java.datatransfer java.xml java.prefs java.desktop java.logging jdk.crypto.ec`,
voir son fichier `release`) n'a PAS de `lib/server/classes.jsa` — contrairement à un JDK
complet (`/usr/lib/jvm/java-21-openjdk-amd64/lib/server/classes.jsa`, présent, confirmé par
comparaison directe). `AutoCreateSharedArchive` crée une archive DYNAMIQUE, qui se pose
forcément par-dessus une archive de BASE déjà chargée (`-Xshare:auto` par défaut) — sans
base, il n'y a rien sur quoi construire, d'où l'échec systématique et silencieux (jamais un
crash, juste un avertissement et aucune accélération). Le gain 12s->5s mesuré au round 7
vient donc ENTIÈREMENT de `TieredStopAtLevel=1`.

- **Piste explorée pour fabriquer une archive de base valide pour CE runtime précis, avant
  de conclure à l'abandon** : demanderait de lancer `-Xshare:dump` DEPUIS L'INTÉRIEUR de ce
  runtime exact (une archive CDS est liée au contenu précis de `lib/modules`, une archive
  dumpée par un JDK complet différent serait rejetée en silence au chargement) — or ni le
  runtime intermédiaire (`app/build/compose/tmp/main/runtime`) ni le runtime final ne
  contiennent de `bin/java` (confirmé : `jlink` est invoqué ici sans lanceur, jpackage
  fournit le sien) : aucun moyen de l'auto-dumper. Une tâche Gradle dédiée pourrait en
  théorie régénérer une archive avec le JDK de compilation exact puis la copier dans le
  runtime avant `createDistributable`, mais resterait couplée étroitement à la version JDK
  exacte utilisée à la compilation (silencieusement invalidée à la moindre mise à jour) pour
  un gain incertain (le round 7 a déjà capté le principal, `TieredStopAtLevel=1`) — non
  retenu, pas relancé.
- `app/build.gradle.kts` : `jvmArgs(...)` ne garde plus que `"-XX:TieredStopAtLevel=1"`.

`./gradlew :app:compileKotlin :app:test :app:createDistributable` → `BUILD SUCCESSFUL`,
**269/269 tests JVM inchangés** ; `.cfg` généré vérifié : ne contient plus que
`java-options=-XX:TieredStopAtLevel=1` (plus aucune trace CDS).

**Round 7ter (2026-08-31/09-01, retour immédiat) — la conclusion du round 7 se révèle un
artefact de méthode de mesure, pas un vrai plancher de ~5s**. `-Xlog:class+load:time` ne
donne rien sur la console (piège découvert en le testant : la portion après le second `:`
est le nom de fichier de SORTIE, pas un décorateur d'horodatage — ça écrit dans un fichier
littéralement appelé `time`, jamais essayé par l'utilisateur en pratique) ; `-XX:
StartFlightRecording` (JFR) a été testé sur un runtime jlinké localement avec le même jeu
de modules AVANT de le proposer à l'utilisateur — `Error ... Module jdk.jfr not found`,
retiré immédiatement sans jamais atteindre une build livrée. Remplacé par trois points de
mesure temporaires directement dans `Main.kt` (`logPerf`, stderr, retirés après lecture).

- **Premier relevé de l'utilisateur avec ces sondes : ~41s au total, dont seulement ~4,25s
  couverts par les points de mesure** (start -> config chargée -> avant `Window()` -> premier
  contenu composé) — ET le détail `-Xlog:startuptime` de CE relevé montrait une VM elle-même
  ~30x plus lente à s'initialiser que la toute première mesure du round 7 (`Create VM` : 1,4s
  contre 48ms) — signal clair d'une machine chargée à cet instant précis (probablement encore
  occupée par le `createDistributable` relancé juste avant), pas un effet des sondes
  elles-mêmes (un `println`/`nanoTime()` coûte des microsecondes, pas 30x sur le bootstrap JVM
  pur qui s'exécute avant que ce code ne tourne).
- **Deux relevés suivants, lancés consécutivement SANS reconstruction entre les deux** :
  ~1,2s puis ~0,8s jusqu'au premier contenu composé. Conclusion retenue : le "~12s -> ~5s"
  du round 7 mesurait systématiquement un lancement fait JUSTE APRÈS un `./gradlew
  :app:createDistributable` — Gradle est lui-même un très gros consommateur de cache disque
  OS, qui évince donc le cache des jars/bibliothèques natives de l'appli entre la
  reconstruction et le lancement suivant, forçant une lecture disque "à froid" à chaque
  fois. Sans reconstruction intercalée (usage quotidien réel : lancer l'appli déjà
  construite, plusieurs fois de suite), le démarrage réel tourne autour de ~1s — bien
  mieux que ce que laissait croire la méthode de mesure du round 7.
- **`TieredStopAtLevel=1` reste conservé** : toujours utile pour le tout premier lancement
  après une reconstruction ou un redémarrage du poste (cache froid), aucun retour négatif
  signalé à l'usage.
- Toutes les sondes temporaires retirées : `Main.kt` revenu à son corps d'expression
  d'origine (`fun main() = application { ... }`), `app/build.gradle.kts` ne garde que
  `jvmArgs("-XX:TieredStopAtLevel=1")`.

`./gradlew :app:compileKotlin :app:test :app:createDistributable` → `BUILD SUCCESSFUL`,
**269/269 tests JVM inchangés** ; `.cfg` généré et `Main.kt` vérifiés sans aucune trace des
sondes de diagnostic.

**Round 7quater (2026-09-01, retour immédiat) — la conclusion "artefact de cache" du round
7ter était FAUSSE À SON TOUR ; investigation mise en pause à la demande de l'utilisateur**.
L'utilisateur mesure toujours ~5s, chaud ou froid, contredisant le round 7ter. Sondes
réintroduites (`logPerf`, mêmes trois points qu'avant + deux nouveaux : `withFrameNanos` —
première frame RÉELLEMENT demandée par Compose, plus proche du rendu qu'une simple
composition — et un `WindowAdapter.windowOpened` sur le `ComposeWindow` AWT sous-jacent,
accessible via `FrameWindowScope.window`, le signal système "fenêtre visible").

- **Résultat, encore contre-intuitif** : `windowOpened` arrive à ~1,4s dans TOUTES les
  mesures de l'utilisateur — mais au chronomètre humain (confirmé via `AskUserQuestion`,
  méthode de mesure = chronomètre jusqu'à fenêtre utilisable) et à l'observation visuelle
  directe (autre `AskUserQuestion` : "rien du tout, puis la fenêtre apparaît complète d'un
  coup"), rien n'est visible avant ~5s. Un `time zettelium-desktop.sh` (fermé dès
  l'apparition) confirme : `real 0m4,524s` alors que NOS PROPRES sondes, dans le même
  run, plafonnaient déjà à 1,393s à `windowOpened`.
- **Conclusion retenue** : il existe un coût stable (~3-4s), indépendant du cache disque
  (contrairement à l'artefact round 7ter), qui se situe entre "AWT considère la fenêtre
  ouverte" et "un pixel réel apparaît à l'écran" — très probablement le pipeline de rendu
  natif Skia/OpenGL (création de contexte GL, compilation de shaders), qui tourne sur son
  propre thread natif et échappe à toute instrumentation Compose/AWT de haut niveau
  possible depuis le code de l'appli.
- **Décision de l'utilisateur, après un choix explicite proposé (`AskUserQuestion` : test
  `-Dskiko.renderApi=SOFTWARE` vs arrêt)** : ni l'un ni l'autre littéralement — l'utilisateur a
  fourni la mesure `time` ci-dessus puis a demandé de **mettre en pause** l'investigation
  ("ça va pour le moment, on arrête là"), tout en gardant un objectif explicite pour plus
  tard ("j'aimerais plutôt passer vers 3 secondes avant l'affichage réel") et en demandant
  explicitement de **garder les sondes en place** (ne pas les retirer cette fois,
  contrairement au round 7ter) pour une reprise future.
- **État laissé intentionnellement** : `Main.kt` contient toujours les 5 points de mesure
  (`logPerf`) ; `app/build.gradle.kts` garde `"-Xlog:startuptime"` en plus de
  `"-XX:TieredStopAtLevel=1"`. Ne pas les retirer sans demande explicite — ce n'est PAS un
  oubli.

`./gradlew :app:compileKotlin :app:test :app:createDistributable` → `BUILD SUCCESSFUL`,
269/269 tests JVM inchangés.

**Round 8 (2026-09-01) — pilote d'un inventaire d'UI comparable Android/desktop/web (dump
`SemanticsNode` Compose) : bloqué par un vrai problème de rendu Skia dans cet
environnement, désactivé par sécurité**. Question exploratoire de l'utilisateur ("un
langage de description pour répertorier les éléments d'UI, pour aider le portage") ->
proposition retenue : Android et desktop utilisent tous deux Compose, qui a son propre
arbre de sémantique (`SemanticsNode`, l'API d'accessibilité/tests) — l'extraire donne un
inventaire structuré comparable, sans introduire de nouveau formalisme. Écran pilote choisi
d'un commun accord : `EditorScreen` (le plus riche).

- **Gap de testabilité comblé au passage, nécessaire pour le pilote** : `ZetteliumAppState`
  et `AppConfig.load`/`.save`/`.configFile` acceptent désormais un `configDir`/`dir`
  optionnel (défaut : le vrai `~/.config/zettelium`, comportement de production inchangé,
  seuls 2 sites d'appel dans `AppState.kt` touchés). Avant ce round, TOUTE instanciation de
  `ZetteliumAppState` — y compris dans un test — lisait/écrivait le vrai dossier de config
  d'un utilisateur réel, ce qui aurait pollué ce test (et tout futur test de ce genre).
- **Dépendance ajoutée** : `testImplementation(compose.desktop.uiTestJUnit4)` (accesseur
  DSL confirmé par désassemblage du plugin Gradle Compose, résout vers `org.jetbrains
  .compose.ui:ui-test-junit4-desktop`) — tourne dans `:app:test` (JVM), PAS un test
  instrumenté Android.
- **`EditorScreenSemanticsTest.kt`, `@Ignore` — problème sérieux trouvé en le lançant** :
  `createComposeRule()`/`setContent`/`waitForIdle()` compilent et démarrent sans souci, mais
  `waitForIdle()` **bloque indéfiniment à ~100% CPU** dans cet environnement. Diagnostiqué
  par `jstack` sur le process du worker de test PENDANT qu'il tournait (pas une supposition) :
  le thread `AWT-EventQueue-0` reste `RUNNABLE`, coincé dans un appel natif
  (`org.jetbrains.skia.Canvas.drawPicture` → `_nDrawPicture`) déclenché par
  `SkikoComposeUiTest.render` — `waitForIdle()` fait donc un VRAI rendu Skia (pas seulement
  un calcul de sémantique comme espéré), et ce rendu ne se termine jamais ici. Cause non
  tranchée : l'affichage de cet environnement (`DISPLAY=:0`, un vrai Xorg via lightdm — PAS
  le Xvfb habituellement blâmé) pourrait ne pas offrir d'accélération matérielle utilisable,
  auquel cas ce serait une variante de la limite déjà documentée (rendu Skia/GL) qui se
  manifeste ici par un blocage silencieux plutôt qu'un `RenderException` propre — OU un vrai
  bug/incompatibilité de ce chemin de test avec ce contenu précis. Indiscernable sans tester
  sur une machine avec un GPU qui fonctionne réellement.
- **Décision initiale : désactivé (`@Ignore`) plutôt que risqué** — un `./gradlew test` qui
  bloquerait indéfiniment sur la machine de l'utilisateur serait bien pire que ce gap resté
  ouvert. Processus zombie nettoyé (`jstack`/`pkill`) avant de continuer — jamais laissé
  tourner en arrière-plan à consommer du CPU indéfiniment.
- **`@Ignore` levé dans la foulée, à la demande de l'utilisateur ("donne la commande que je
  teste de mon côté")** : `@Test(timeout = 30_000)` ajouté en filet de sécurité JUnit
  (complète, sans remplacer, le `timeout` shell externe recommandé — un `Thread.interrupt()`
  JUnit ne garantit pas de débloquer un appel natif, seul un signal OS le fait à coup sûr).
  Commande donnée à l'utilisateur : `timeout -k 10 60 ./gradlew --no-daemon :app:test
  --tests "com.zettelium.app.ui.EditorScreenSemanticsTest"` — `--no-daemon` est important :
  un `./gradlew` normal délègue à un daemon Gradle persistant que `timeout` sur le seul
  process client ne tue PAS (confirmé ici : le worker de test a survécu 44 minutes après
  qu'un premier `timeout 180`/arrêt de tâche a rendu la main) ; `-k 10` escalade en SIGKILL
  si le SIGTERM initial ne suffit pas.

`./gradlew :app:compileKotlin :app:test :app:createDistributable` → `BUILD SUCCESSFUL`,
**270 tests listés, 269 exécutés + 1 ignoré (`EditorScreenSemanticsTest`, volontaire)** —
aucune régression sur les 269 préexistants, aucun blocage du build.

**Round 8bis (2026-09-01, retour immédiat) — cause confirmée, correctif validé de bout en
bout par l'utilisateur sur sa vraie machine : le pilote fonctionne**. L'utilisateur a lancé
la commande donnée round 8 sur son poste réel — **bloque aussi chez lui** (`TestTimedOutException`
à 30s, build proprement en échec grâce au filet JUnit, aucun process zombie cette fois).
Écarte donc définitivement l'hypothèse "GPU/rendu indisponible spécifique au sandbox" du
round 8 : le blocage se reproduit aussi dans une session graphique avec GPU.

- **Vraie cause identifiée** : `EditorScreen` contient un `BasicTextField` dont le curseur
  clignotant reprogramme indéfiniment son propre effet (`delay()` en boucle, comportement
  PAR DESIGN d'un champ de texte vivant, jamais un bug) — `waitForIdle()`/`autoAdvance`
  attendent justement l'ABSENCE de tout travail programmé, qui n'arrive donc jamais tant
  qu'un champ de texte anime son curseur. Piège documenté des tests Compose avec champ de
  texte, pas spécifique à ce projet.
- **Correctif** : `composeTestRule.mainClock.autoAdvance = false` avant `setContent`, puis
  `repeat(5) { composeTestRule.mainClock.advanceTimeByFrame() }` au lieu de `waitForIdle()`
  — la sémantique (texte/rôles/actions) est déjà stable après quelques frames de
  composition/mise en page, bien avant que l'animation de curseur ne devienne pertinente
  pour un inventaire structurel. `@Test(timeout = 30_000)` conservé comme filet de sécurité
  permanent (bonne pratique pour tout test Compose UI, pas seulement le temps de ce
  diagnostic).
- **Confirmé fonctionner de bout en bout** : `BUILD SUCCESSFUL` sur la machine de
  l'utilisateur, fichier produit (`app/build/ui-inventory/desktop-EditorScreen.txt`) lu et
  vérifié — contient bien la structure attendue : bouton Retour, titre de la note, boutons
  TOC/Liens entrants/Aperçu/Enregistrer/Plus d'actions (exactement la barre d'appli round 6),
  puis le champ éditable avec son `EditableText` (contenu réel de la note de test). Le
  mécanisme SemanticsNode est donc validé comme technique d'inventaire d'UI pour Compose.
- **Fait d'environnement** : un build lancé sous un autre compte Linux sur le même dossier
  peut laisser dans `app/build` des fichiers illisibles ou non supprimables (permissions).
  À garder à l'esprit en cas d'erreur `Permission denied` au build.

`./gradlew :app:compileKotlin :app:test :app:createDistributable` → `BUILD SUCCESSFUL`
(le conflit de permissions ci-dessus s'est résolu de lui-même au lancement suivant),
**270/270 tests JVM passent, `EditorScreenSemanticsTest` inclus** (exécuté en ~1s).

**Round 9 (2026-09-06) — extension du pilote d'inventaire d'UI à `BrowserScreen` et
`SettingsScreen`** : suite explicite du round 8/8bis, demande de l'utilisateur après
comparaison de la barre d'outils de `EditorScreen` sur les 3 plateformes (quasi identique,
rien à corriger) — étendre l'inventaire à d'autres écrans pour trouver de vrais écarts.

- **`BrowserScreenSemanticsTest.kt`/`SettingsScreenSemanticsTest.kt`** (nouveaux, même
  famille qu'`EditorScreenSemanticsTest`) : même technique (`autoAdvance = false` +
  `advanceTimeByFrame()`, jamais `waitForIdle()`), dump dans `app/build/ui-inventory/
  desktop-{Browser,Settings}Screen.txt`. Ont tourné du premier coup dans CET environnement
  (contrairement à `EditorScreenSemanticsTest` au round 8) — confirme que le blocage
  d'alors était bien le piège du curseur clignotant (round 8bis), pas une limite de rendu
  Skia propre à cet environnement.
- **Comparaison croisée avec les dumps équivalents Android (round 48)/web (round 40/41,
  voir leurs CLAUDE.md/HISTORY.md respectifs) — écarts réels trouvés, décision utilisateur
  sur lesquels corriger** :
  - Bouton "Rafraîchir" (⟳) absent d'Android — non corrigé (l'utilisateur a choisi de ne
    pas y toucher pour l'instant).
  - "Nouvelle note" caché derrière le menu "⋮" côté web (desktop/Android l'ont toujours
    visible) — corrigé côté web (voir CLAUDE.md web, round 41), rien à changer ici.
  - Trois mécanismes différents pour "Ajouter aux favoris" (desktop : bouton étoile
    toujours visible ; Android : clic long sans affordance ; web : dans le menu "⋮" + étoile
    passive) — unifiés sur LE mécanisme de desktop (déjà en place ici, rien à changer côté
    desktop) : voir CLAUDE.md web round 41 et HISTORY.md Android round 49 pour les
    correctifs côté web/Android.

`./gradlew :app:compileKotlin :app:test :app:createDistributable` → `BUILD SUCCESSFUL`,
272/272 tests JVM (270 précédents + les 2 nouveaux).

**Round 10 (2026-09-06, même journée) — cinq demandes explicites de l'utilisateur suite au
round 9** : retrait du réglage de tri redondant, port du gestionnaire de thèmes de
l'éditeur depuis Android, menu "⋮" pour la liste des dépôts, "couleur du dépôt"/"retirer le
dépôt" dans "Options du dépôt", et réindexation en arrière-plan au démarrage (retour
utilisateur sur une latence perçue à l'ouverture de la recherche).

- **Réglage de tri retiré des Réglages** (`SettingsScreen.kt`) : section "Navigateur"
  (Nom/Dernière modification) supprimée — redondante avec le bouton de tri du navigateur,
  seul point d'accès sur Android/web. Clés i18n `settings.sortSection`/`sortOrder`/
  `sortName`/`sortModified` retirées des deux langues (`sortOrder` était déjà orpheline
  avant ce round, profité du passage pour la nettoyer aussi).
- **Port du gestionnaire de thèmes de l'éditeur** (`EditorThemesScreen.kt`, nouveau —
  demande explicite : "rajoute comme sur android la modification de thème sur desktop") :
  liste des thèmes (fixes + personnalisés) avec sélection/duplication/édition/suppression,
  éditeur à onglets Sombre/Clair pour les 6 couleurs (fond/texte/sélection/titres/
  commentaires/balisage). `EditorColorScheme`/`EDITOR_COLOR_SCHEMES` existaient déjà côté
  desktop (round 3, jamais exploités que par la palette FIXE des Réglages) — ce qui
  manquait : la persistance des thèmes personnalisés (`AppConfigState.customEditorSchemes`,
  nouveau, sérialisé en `.ini` comme `encodeRepositories` : une ligne par thème, 13 champs
  séparés par tabulation) et l'écran lui-même. Nouvel écran `Screen.EditorThemes`, ouvert
  depuis un bouton "Modifier les couleurs du thème" sous le sélecteur de palette des
  Réglages (qui liste maintenant aussi les thèmes personnalisés, pas seulement les fixes).
  Piège de nommage évité : Android a DEUX fichiers `ColorPickerDialog.kt`/composables
  distincts (roue teinte/saturation générique pour les thèmes d'éditeur vs palette fixe
  pour la couleur d'un dépôt) alors que desktop n'avait porté QUE le second (sous ce même
  nom de fichier, fonction `RepositoryColorPickerDialog`) — le générique est ajouté ici sous
  `EditorColorPickerDialog.kt` (fonction `ColorPickerDialog`, pas de collision). Seul vrai
  écart de portage : `android.graphics.Color.colorToHSV`/`HSVToColor` n'existent pas sur JVM
  desktop — conversion RGB↔HSV réécrite en Kotlin pur (formules standard), le reste
  (`Canvas`/`pointerInput`/gestes de `androidx.compose.foundation`) porte tel quel.
- **Menu "⋮" pour couleur/retrait sur la liste des dépôts** (`RepositoryPickerScreen.kt`,
  demande explicite) : remplace le clic direct sur la pastille de couleur + l'icône
  poubelle séparée par UN SEUL bouton "⋮" + `DropdownMenu` (2 entrées), mécanisme identique
  à Android. Renommer reste une icône à part, toujours visible — Android n'a pas
  d'équivalent à cet endroit (seulement depuis "Options du dépôt"), pas de raison de
  dégrader ce que desktop a déjà.
- **"Couleur du dépôt"/"Retirer le dépôt" dans "Options du dépôt"** (`BrowserScreen.kt`,
  demande explicite, "dans tous les modes") : `state.removeRepository`/`.setColorTag`
  existaient déjà (round 4) — gérait déjà la navigation hors de l'écran si le dépôt affiché
  est celui qu'on retire (`AppState.removeRepository`, `screen = Screen.RepositoryList`),
  rien à ajouter côté logique, seulement l'UI (2 lignes cliquables + les mêmes dialogues
  que la liste des dépôts).
- **Réindexation de tous les dépôts en arrière-plan au démarrage** (`Main.kt`, retour
  utilisateur : "il y avait de la latence lorsqu'on clique sur la recherche... il faudrait
  le faire au démarrage") : cause identifiée par lecture directe du code, pas supposée —
  `SearchScreen`/`BrowserScreen` déclenchent déjà `ensureIndexed` (incrémental par mtime),
  mais seulement à l'entrée de leur propre écran ; cliquer "Rechercher" depuis l'ACCUEIL
  (`Screen.Search(null)`, portée "tous les dépôts" toujours) déclenche donc `ensureAllIndexed()`
  en PREMIER pour chaque dépôt jamais encore parcouru cette session — tout le coût
  d'indexation payé d'un coup, pile au moment perçu comme "je clique sur recherche".
  Corrigé par un `LaunchedEffect(Unit)` dans `Main.kt`, ajouté APRÈS le point de mesure
  "premier contenu de Window() composé" (les 5s de démarrage déjà mesurées/acceptées round
  2, volontairement non retouchées) et sur `Dispatchers.IO` (jamais le dispatcher de
  composition).
  - **Piège de concurrence trouvé en le concevant, pas en le vivant** : `Indexer.byRepo`
    est une simple `MutableMap`, jamais accédée jusqu'ici que depuis des `LaunchedEffect`
    (donc implicitement sérialisée sur le même dispatcher de composition) — un appel
    `Dispatchers.IO` en parallèle d'un écran qui indexe le MÊME dépôt au même instant
    aurait été une vraie corruption de structure (`ConcurrentModificationException` ou
    pire), pas juste une lenteur. Corrigé par un `synchronized(lock)` sur chaque accès à
    `byRepo`/aux maps qu'elle contient — délibérément PAS autour de `buildEntry()` (le
    parsing/I/O coûteux) : seules les lectures/écritures de la map elle-même sont
    synchronisées (de l'ordre de la microseconde), pour qu'une réindexation
    d'arrière-plan longue ne bloque jamais un `entries()`/`searchByName()` appelé depuis
    la composition pendant tout son déroulement.

`./gradlew :app:compileKotlin :app:test :app:createDistributable` → `BUILD SUCCESSFUL`,
272/272 tests JVM inchangés (ce round n'ajoute aucun nouveau test — écrans/logique
nouveaux non couverts, cohérent avec la limite Skiko/Xvfb documentée pour les tests UI
Compose Desktop dans cet environnement).

**Round 11 (2026-09-10) — greffons JS enfin implémentés (gap "hors MVP" comblé), plus les
3 mêmes améliorations livrées côté Android/web le même jour**. Demande explicite de
l'utilisateur, choix de moteur confirmé via `AskUserQuestion` (GraalJS, piste déjà notée
dans PLAN.md section 5 comme "à évaluer").

- **`plugin/PluginHost.kt`** (nouveau) : `org.graalvm.polyglot:polyglot`/`:js` 24.1.1
  (édition "communauté", tourne sur ce JDK 21 standard sans image native — confirmé résolu
  et exécuté réellement via un test JUnit, `PluginHostTest.kt`, pas seulement compilé).
  `Context.newBuilder("js").allowAllAccess(false)` : aucune capacité hôte exposée au
  script, même isolation que QuickJS côté Android. Une instance de `Context` neuve par
  appel, jamais réutilisée, même principe que les 2 autres ports. `runAction`/`readName`
  (ce dernier lit `Plugin.name` sans exécuter `action`, pour l'affichage dans le menu).
  `plugin/PluginCursor.kt` porté à l'identique d'Android (`PLUGIN_CURSOR_MARKER`,
  `stripPluginCursorMarker`).
- **`FileRepositoryAccess.PLUGINS_DIR_NAME` retiré de `RESERVED_DIR_NAMES`** — dossier
  "neutre", navigable/éditable comme les autres (`backups/` reste exclu). Nouvelle
  `listPluginFiles(root)`.
- **Menu "Greffons"** (`EditorScreen`, entrée dans le "⋮" après "Restaurer une sauvegarde",
  `PluginRunDialog.kt` nouveau — `Dialog`, même gabarit que `BackupRestoreDialog`) : exécute
  le script sur le texte courant à partir du curseur, applique le résultat via
  `applyNewText` (dirty/undo, jamais un écrasement direct — même précaution que la
  restauration de sauvegarde).
- **Dépôt de greffons partagés** (`AppConfigState.globalPluginsRepositoryId`, nouvelle
  section Réglages "Greffons", `ExposedDropdownMenuBox` même gabarit que le sélecteur de
  thème) : `EditorScreen.collectPluginFiles` fusionne `plugins/` du dépôt courant avec
  celui du dépôt désigné, courant prioritaire si même nom de fichier — même mécanisme
  qu'Android/web (voir leurs journaux respectifs, même jour). `id` de dépôt étant un UUID
  local, volontairement absent de `DurableConfigStore` (même raisonnement que `favorites`).
- **`Plugin.name` affiché dans le menu** (`PluginHost.readName`, repli sur le nom de
  fichier si absent/invalide) — lu une fois par greffon à l'ouverture du menu.
- **Vérifié par exécution RÉELLE de GraalJS** (pas seulement compilation/tests purs comme
  le reste de ce projet) : `PluginHostTest.kt` (8 cas — exécute `Plugin.action`, transmet
  le curseur, gère une exception JS/un `Plugin` absent, lit `Plugin.name`, le marqueur de
  curseur) tourne dans `:app:test` (JVM), confirmant que le moteur s'initialise et évalue
  du JS pour de vrai dans cet environnement, contrairement à la limite Skiko/Xvfb qui
  bloque tout rendu visuel. Jars GraalJS (`polyglot`/`js-language`/`truffle-*`/`regex`/
  `icu4j`) confirmés inclus dans la distribution native (`:app:createDistributable`, `ls`
  sur `lib/app/`) — pas seulement résolus au classpath de compilation.

`./gradlew :app:compileKotlin :app:test :app:createDistributable` → `BUILD SUCCESSFUL`,
**280/280 tests JVM passent** (272 précédents + 8 `PluginHostTest`). **Non vérifié
visuellement — même limite Skiko/Xvfb que tous les rounds précédents** : le rendu du menu
"Greffons"/`PluginRunDialog`/la section Réglages n'a jamais été vu à l'écran par Claude,
seule l'exécution réelle du moteur JS (JUnit) et le build/packaging le sont.

**Round 12 (2026-09-11) — recherche insensible aux accents, réglage casse/accents, "x"
pour effacer** : demande explicite, même jour qu'Android (round 52)/web (round 44).
- **`Indexer.foldForSearch(s, sensitive)`** (nouveau, `java.text.Normalizer` NFD + retrait
  `\p{Mn}+` + minuscules sauf si `sensitive`) — `searchByName`/`searchByTag`/
  `searchByContent` gagnent un paramètre `sensitive: Boolean = false` et l'appliquent aux
  deux côtés de la comparaison (déjà en Kotlin pur, pas de SQL ici — contrairement à
  Android, aucune migration de schéma nécessaire).
- **`AppConfigState.searchAccentSensitive`** (défaut `false`), nouvelle section Réglages
  "Recherche" (entre Fichiers et Zettelkasten) — exportée dans `zettelium.ini`.
- **"x" pour effacer** (`SearchScreen`, `trailingIcon` conditionnel sur `OutlinedTextField`,
  `Icons.Filled.Clear`) — absent jusqu'ici, seul gap réel trouvé côté desktop pour cette
  demande (Android avait le même manque, web l'avait déjà).
- **Coût CPU négligeable** (question explicite) : passe linéaire sur du texte déjà en
  mémoire (`notes_fts`-like — en fait l'index en mémoire de ce port), même ordre de
  grandeur que le `.lowercase().contains()` déjà en place.
- 4 tests JVM (`IndexerTest.kt`) : `foldForSearch` replie/preserve selon `sensitive`,
  `searchByName` insensible par défaut puis strict en mode sensible, `searchByContent`
  insensible.

`./gradlew :app:compileKotlin :app:test :app:createDistributable` → `BUILD SUCCESSFUL`,
**284/284 tests JVM passent** (280 précédents + 4). **Non vérifié visuellement — même
limite Skiko/Xvfb.**

**Round 13 (2026-09-11) — résultats de recherche : extrait de contenu réel au lieu du
titre, mode "Nom" ne matche plus le titre** : deux bugs réels signalés par l'utilisateur,
même jour qu'Android (round 53)/web (round 45) — desktop avait les deux défauts depuis
toujours (pré-existants au round 12, pas introduits par lui).
- **`Indexer.searchByName` matchait aussi `Note.title`** — retiré, ne matche plus que
  `fileName`.
- **Les résultats affichaient TOUJOURS `note.title`**, y compris en mode Contenu — aucun
  extrait de contenu n'existait ici (contrairement au web, qui en avait déjà un, imparfait
  — voir son round 45).
- **`Indexer.contentExcerpt`** (nouveau, pur, testé) : 10 mots avant/10 mots après la
  correspondance, pas une ligne entière ni un nombre de caractères fixe — même algorithme
  que web/Android (fenêtre large en caractères d'abord, affinée en mots, sauts de ligne
  ignorés). `Indexer.searchByContent` renvoie maintenant `List<Pair<Note, String?>>` (note
  + extrait) au lieu de `List<Note>` — le contenu est de toute façon déjà lu du disque à
  chaque recherche ici (pas d'index persistant, PLAN.md Phase 4), aucun coût
  supplémentaire. `SearchScreen`'s `contentExcerpts: Map<String, String>` (clé
  "repositoryId/path") affiché à la place du titre en mode Contenu.
- 4 tests JVM (`IndexerTest.kt`, dont 2 mis à jour pour le nouveau type de retour) :
  `searchByName` ignore le titre, `contentExcerpt` sans correspondance/centrage/troncature
  à 10 mots avec `…`.

`./gradlew :app:compileKotlin :app:test :app:createDistributable` → `BUILD SUCCESSFUL`,
**288/288 tests JVM passent** (284 précédents + 4). **Non vérifié visuellement — même
limite Skiko/Xvfb.**

**Round 14 (2026-09-18) - parité Android round 55 : images markdown** :
`Txt2TagsRegexes.kt`/`Txt2TagsInline.kt` recopiés d'Android (seule divergence
restante du parseur partagé) : `![alt](chemin)` reconnu comme `Image`.
`Txt2TagsInlineTest.kt` aligné (+3 tests). `./gradlew test` : 291/291.

**Round 15 (2026-10-02) - parité Android rounds post-55 (réglages d'aperçu, polices
importées, sélection dans l'aperçu)** : relevé de ce qu'Android a ajouté depuis le round 14
(`HISTORY.md` Android, après "Round 55") puis port de ce qui a un sens sur desktop.
- **Réglages d'aperçu** (Réglages > Aperçu) : police, taille (défaut 14), échelle des titres,
  interligne, marge horizontale (16). `AppConfigState.preview*`, clés `.ini` identiques à
  Android (`preview_font_family`, `preview_font_size_sp`, ...), exportées dans `zettelium.ini`.
  `PreviewStyle`/`LocalPreviewStyle` dans `PreviewScreen.kt` (même mécanisme qu'Android) ;
  les défauts reproduisent le rendu d'avant.
- **Polices importées** : `CustomFonts.kt` copie un `.ttf/.otf/.ttc` (`JFileChooser`) dans
  `<config>/fonts/`, validé via Skia (`FontMgr.makeFromFile`), référence `custom:<fichier>`
  pour l'éditeur ET l'aperçu ; supprimer une police en usage remet Monospace / défaut.
  `resolveFontFamily` (libellé `EDITOR_FONTS` ou `custom:`) remplace la recherche directe.
- **Sélection/copie** : `PreviewContent` enveloppé dans un `SelectionContainer`.
- **Non portés (spécifiques Android)** : résultats de recherche au-dessus du clavier (IME),
  menu Coller au clic long sur ligne vide, Photo Picker "Insérer une image".
- Tests : `CustomFontsTest` (5), `./gradlew test` : 296/296. Rendu visuel non vérifié ici.

**Round 15bis (2026-10-02, retour immédiat)** : menu "⋮" de l'éditeur aligné sur Android -
icônes d'action sur chaque entrée, plus "Renommer" (`RenameNoteDialog`, enregistre d'abord puis
rouvre sur le nouveau chemin), "Chiffrer/Déchiffrer la note" et "Réglages". Chiffrement QOwnNotes
porté dans `EditorScreen` (état local, pas de ViewModel) : mot de passe demandé à l'ouverture
(`NotePasswordDialog`, annuler = contenu brut avec bloc chiffré intact), rechiffrement à
l'enregistrement (`performSave`), restauration de sauvegarde déchiffrée, icône cadenas dans la
barre. "Réglages" passe par `requestLeave` puis `state.settingsReturn` (le bouton retour y
ramène ; la note est rouverte depuis le disque, contrairement à Android dont le ViewModel survit).
Binaire reconstruit (`./gradlew :app:createDistributable`). Non vérifié visuellement.

**Round 15ter (2026-10-03, retours d'usage)** : (1) curseur hors vue en bas de note : le
`BasicTextField` est dans un `verticalScroll` parent qui ne le suit pas - `onTextLayout` +
`LaunchedEffect` sur la sélection font défiler jusqu'au curseur (`EditorScreen`). (2) Ascenseurs
(`Scrollbars.kt`) sur éditeur, aperçu, recherche et navigateur. (3) Crash greffons
(`NoClassDefFoundError: sun/misc/Unsafe` dans Truffle) : le runtime jlink n'embarquait pas
`jdk.unsupported` ; ajouté via `nativeDistributions.modules(...)` dans `app/build.gradle.kts`
(vérifié dans `lib/runtime/release` du binaire, pas exécuté). Mode "Sans ID" de la recherche,
"Favoris en premier" et menu "⋮" alignés sur Android (voir rounds précédents).

**Round 15quater (2026-10-03)** : portage Android des lignes vides en aperçu
(`Txt2TagsParser.parse(keepBlankLines = true)` -> `BlankLines`, rendu en espace vertical) et des
réglages d'aperçu "Marge gauche du texte" (hors titres) / "Espace titre / texte" (`previewTextIndent`,
`previewHeadingSpacing`, clés `.ini` `preview_text_indent_dp`/`preview_heading_spacing_dp`).
Défauts d'ID `id\d{8}x\d{6}|\d{14}` / `id%Y%M%Dx%h%m%s` et détection d'ID isolée hors URL dans le texte.

**Round 16 (2026-10-08) - greffons, contrat v2 (choix, sélection, affichage)** : voir
`../zettelium-plugins/CLAUDE.md` ("Contrat v2"). `PluginHost.runAction` renvoie désormais un
`PluginOutcome` (`Replace`/`Message`/`Display`, `plugin/PluginOutcome.kt`) et accepte
`selection`/`choice` ; `readChoices` lit `Plugin.choices`. UI : `PluginChoiceDialog` (choix
après sélection du greffon), `PluginDisplayDialog` (Canvas Compose, noir sur blanc).
`PluginHostTest` : 19 cas dont l'exemple `barcodes.js` exécuté pour de vrai dans GraalJS ;
`./gradlew test` : 313/313. Rendu des dialogues non vérifié visuellement (limite habituelle).

**Round 17 (2026-10-11) - greffons v2 complets (vue HTML, activation) + dernière note
rouverte** :
- `PluginOutcome.Html` (protocole `H`, `RUN_SCRIPT` aligné sur Android) : la page est écrite
  dans un fichier temporaire (`plugin/PluginHtmlPage.kt`, CSP `default-src 'none'` en meta) et
  ouverte dans le navigateur système (`Desktop.browse`, repli `xdg-open`). Pas de WebView
  intégrée (Compose Desktop n'en a pas). Message `editor.pluginBrowserFailed` si échec.
- Liste des greffons : icône de réglage -> cases à cocher (`AppConfigState.disabledPlugins`,
  noms de fichier, clé `.ini` `disabled_plugins`), comme Android.
- Dernière note ouverte : `AppConfigState.lastOpened*` (dépôt, chemin, ligne), écrits par
  `ZetteliumAppState.setLastOpened` (écriture locale seule) 400 ms après chaque changement de
  ligne ; `reopenLastNote()` au démarrage ouvre `Screen.Editor(..., initialLine)` si le fichier
  existe encore (curseur placé en début de ligne). Si l'appli est fermée avant la fin du délai,
  la dernière ligne n'est pas retenue.
- Tests : `PluginHostTest` (+3 : Html, CSP, `abc-music.js` réel), `AppConfigLastOpenedTest` (2).
  `./gradlew test` OK, distribution régénérée. Rendu/ouverture navigateur non vérifiés ici.

## Décisions structurantes (ne pas revenir dessus sans discussion)

- **Package `com.zettelium.app`** identique à zettelium-android, choisi explicitement
  pour permettre la copie de code pur sans aucune modification — voir SKILLS.md.
- **Pas de base de données** — index en mémoire (`Indexer`), reconstruit par scan du
  dépôt, jamais la source de vérité. Même principe que `zettelium-web`.
- **`java.io.File` direct**, pas de SAF/File System Access API — contrainte
  spécifiquement absente sur un JVM desktop, voir PLAN.md décision 4.
- **Réutilisation par copie/adaptation**, jamais par dépendance de module entre
  `zettelium-desktop` et `zettelium-android`/`zettelium-web` — même principe que toute
  la famille (writerdeck et zettelium).
- **Greffons JS via GraalJS** (`org.graalvm.polyglot:js`, round 11) — moteur choisi et
  implémenté, ne pas rouvrir la question du choix de moteur sans discussion.
- **i18n via `java.util.ResourceBundle`** (`i18n/Strings.kt`, round 2), pas de mécanisme
  maison — voir "Statut" round 2 pour le raisonnement complet.
- **Fenêtres modales via `androidx.compose.ui.window.Dialog`**, pas `ModalBottomSheet`
  façon Android (round 2) — une feuille glissant depuis le bas ne correspond à aucune
  convention desktop.

## Voir aussi

- `../zettelium-android/CLAUDE.md`/`PLAN.md`/`SKILLS.md` — historique complet et
  conventions du portage Android source, pour toute la logique métier portée ici.
- `../zettelium-web/PLAN.md`/`CLAUDE.md` — portage frère, format/ton de documentation
  imité par ce projet, décisions déjà prises en commun (index en mémoire, config `.ini`
  durable) à ne pas redécider.

## Ne jamais faire

- Ne jamais commiter au nom de l'utilisateur sans demande explicite.
- Ne jamais prétendre avoir vérifié le rendu visuel de l'UI dans cet environnement —
  seule la compilation/les tests/le packaging le sont (voir "Statut", limite Skiko/Xvfb).
- Ne pas redécouvrir les pièges déjà résolus côté `zettelium-android`/`zettelium-web`
  (motif d'ID vs format de génération, cache d'index à invalider si le motif change,
  `.trim()` sur le motif d'ID, réparation de liens en O(N) par note pas O(N×M)) — les
  journaux de ces deux projets documentent ces corrections en détail.
- Ne jamais appeler `waitForIdle()` dans un test Compose Desktop UI
  (`createComposeRule()`) — cause IDENTIFIÉE et corrigée round 8bis : `waitForIdle()`
  boucle tant qu'il reste un travail programmé, or le curseur clignotant d'un
  `BasicTextField` reprogramme indéfiniment son propre effet, donc `waitForIdle()` ne
  revient jamais (bloqué à 100% CPU dans un rendu Skia natif). Utiliser
  `mainClock.autoAdvance = false` + quelques `advanceTimeByFrame()` manuelles à la place —
  voir `EditorScreenSemanticsTest`, qui tourne maintenant normalement (~1s) dans
  `:app:test`, aucun `timeout` externe nécessaire une fois ce piège évité.

## Onglets de notes (2026-10-30)

Bande d'onglets EN BAS de l'éditeur (`ui/EditorTabBar.kt`, montée par `ZetteliumApp` autour d'`EditorScreen`, visible avec 2+ onglets). Liste persistée dans `AppConfigState.openTabs` (`repoId\tchemin`, 10 max) ; l'onglet actif est la note affichée (`Screen.Editor`). API dans `ZetteliumAppState` : `openNoteInTab` (navigateur/recherche : ajoute ou active), `replaceCurrentTab` (lien/backlink/renommage : REMPLACE l'onglet courant, ou le ferme si la cible est déjà ouverte), `closeTab`, `cycleTab` ; renommage/suppression/déplacement depuis le navigateur mettent la liste à jour. Un seul `EditorScreen` monté : changer d'onglet perd l'historique annuler ; la dernière ligne vue de chaque onglet est gardée EN MÉMOIRE seulement (`tabLines`, `editorScreenFor`), perdue au redémarrage sauf pour la dernière note (`lastOpenedLine`) ; les modifications non enregistrées restent protégées par `requestLeave`. Menu clic droit : "Suivre le lien dans un nouvel onglet". Garde-fou : `state.requestLeaveHook` (enregistré par l'éditeur) est utilisé par la barre, Ctrl+Tab / Ctrl+Maj+Tab (cycle) et Ctrl+W (fermer) dans `Main.kt`. Lien maintenu dans l'aperçu (`detectTapGestures.onLongPress`, uniquement pour les paragraphes contenant un lien) : dialogue "onglet courant / nouvel onglet". `EditorTabsTest` (4 tests) ; rendu et appui long non vérifiés visuellement.

## Démarrage et indexation à la demande (2026-11-27)

Demande : 3-4 s maximum (environ 10 s constatées), pouvoir noter sans attendre le parcours des notes.

- **Cause principale, invisible aux sondes `logPerf`** : le lanceur natif jpackage exécute `rpm -qf` et deux fois `dpkg -S` avant de créer la JVM (environ 2,4 s sur ce poste, 8000 paquets). Corrige la conclusion du round 7quater : les "3-4 s invisibles" n'étaient pas (seulement) Skia/OpenGL.
- `zettelium-desktop.sh` et `run.sh` (identiques) lancent désormais le Java 21 du système, options et classpath lus dans le `.cfg`, avec archive AppCDS dans `~/.cache/zettelium/app.jsa` (écrite à la sortie ; premier lancement après reconstruction plus lent). Repli sur le lanceur natif si ce Java manque. Ne pas mettre ces options CDS dans Gradle (round 7bis). Le binaire natif lancé directement garde le coût du lanceur et n'a pas le cache CDS (seule l'indexation à la demande s'applique).
- **Plus aucun parcours au lancement ni à l'ouverture** (`Main.kt`, `EditorScreen`, `BrowserScreen`). `ensureIndexedAsync` (hors thread d'interface, un parcours à la fois par dépôt) est appelé par la recherche, le suivi de lien, le choix de lien, les rétroliens et la réparation. Contrepartie assumée : la première recherche attend l'indexation (barre de progression), et le badge de rétroliens n'apparaît qu'après ouverture du panneau. Remplace la réindexation en arrière-plan au démarrage.
- `Txt2TagsParser.title` : l'index n'analyse plus toute la syntaxe de chaque note (rétroliens sur 15 000 notes de test : plus de 99 s avant, environ 7 s après).
- Mesures en écran virtuel (rendu logiciel, 15 000 notes) : fenêtre en environ 0,8 s avec cache, 1,9 s sans. Sur l'écran réel, sans notes : 3,8 s avec le lanceur natif, 1,3 s en Java direct, 0,75 s avec AppCDS. Indexation seule : environ 2,5 à 2,8 s pour 15 000 notes en cache chaud. Pas encore mesuré dans la session et sur la base réelles de l'utilisateur.
- 327 tests JVM, tous verts. Les sondes `logPerf` et `-Xlog:startuptime` ont été retirées le 2026-11-28 (démarrage jugé bon).
- Tests graphiques : uniquement sous `xvfb-run`, jamais sur `:0`.
- Archive périmée (reconstruction, mise à jour de Java) : le script la supprime, car Java ne remplace pas ce fichier en lecture seule (vérifié : sans cela le gain est perdu).

## Recherche, onglets, raccourcis (2026-11-28, desktop seulement)

- Champ actif à l'ouverture : écran Recherche (aussi après changement de mode ou de portée) et barre de recherche dans la note.
- Onglets : glisser pour réordonner (`moveTab`, `dropIndex`), clic droit "Fermer tous les autres onglets" (garde-fou si l'éditeur actif se ferme). Au-delà de 10 onglets, c'est toujours le plus à gauche qui est évincé, donc selon l'ordre choisi.
- Raccourcis : `ui/Shortcuts.kt` (actions, défauts Ctrl+S/G/W/F, Ctrl+Tab), réglables dans Réglages, saisis au clavier. Seuls les écarts aux défauts sont enregistrés (clé `shortcuts` de `config.ini`, absente de l'export `zettelium.ini`). Ctrl, Alt ou F1-F12 obligatoire. Après un raccourci, le caractère produit par la touche (Alt+lettre) est absorbé dans `Main.kt`.
- Vérifié sous Xvfb (saisie réelle, clavier français : `[[ | # @` intacts) : focus, glisser, menu d'onglet, garde-fou, réattribution, Ctrl+F, Ctrl+J, Alt+I. Pas essayé : F1-F12, réorganisation avec une barre d'onglets plus large que la fenêtre.
- Ne pas lancer `createDistributable` pendant que l'application de l'utilisateur tourne depuis `app/build` (à vérifier avec `ps`) : cela remplace ses jars. Compiler avec `:app:test :app:jar` et tester à part.
- Ctrl+F (recherche) dépend de l'écran : dans une note, barre de recherche (ou focus si déjà ouverte, plus de bascule) ; dépôt : recherche dans ce dépôt ; accueil : recherche globale.
- Sans élément actif, Compose Desktop ne transmet aucune touche à la fenêtre : `KeyboardTarget` (`ZetteliumApp.kt`) reprend le focus sur l'accueil, le navigateur et l'éditeur. Tout nouvel écran sans champ de saisie doit l'utiliser s'il a des raccourcis. Pour tester le focus au lancement sous Xvfb, démarrer un gestionnaire de fenêtres (`openbox`), sinon faux négatif.

## Version Windows (2026-11-28)

`./build-windows.sh` -> `app/build/windows/zettelium-windows-x64.zip` : portable (décompresser, lancer `Zettelium.exe`), JRE Temurin 21 inclus tel quel (téléchargé une fois dans `windows/cache`), jars via la tâche `windowsLibs`, lanceur `windows/launcher.c` (mingw). Pas d'installeur : jpackage ne compile pas depuis Linux, un MSI demanderait une CI Windows.

- Corrigé pour Windows : échappement du `.ini` (`C:\...\notes` était coupé ; Android a le même code mais stocke des URI, non modifié), config dans `%APPDATA%\Zettelium`, `Ctrl+Alt` et `Alt+F4` refusés comme raccourcis.
- Pas de CDS : avec `AutoCreateSharedArchive` la fenêtre n'apparaissait pas sous Wine.
- Vérifié sous Wine seulement : lancement, dépôt `C:\notes`, saisie, enregistrement (CRLF conservés ; les nouvelles lignes saisies seraient en LF seul, non vérifié), greffons. Wine exige `-Djava.security.properties` avec SunMSCAPI en tête (plantage de `NetworkInterface`) et `skiko.renderApi=SOFTWARE`, pour le test uniquement.
- **Jamais essayé sur un vrai Windows** (AltGr, rendu GPU, SmartScreen).

## Info-bulles, menu du dépôt, note dérivée (2026-11-28)

- `ui/TipIconButton.kt` (`Tip`, `TipIconButton`, 1,5 s) : icônes du navigateur, de l'éditeur et de la barre d'onglets. Pas sur l'accueil, la recherche ni les réglages.
- Le "⋮" du dépôt est un menu déroulant (le dialogue "Options du dépôt" est supprimé ; renommer ouvre un petit dialogue).
- Greffon "Créer une note dérivée" : 6e paramètre `noteName` et résultat `newNote`, voir `../zettelium-plugins/CLAUDE.md`. Dialogue partagé `ui/NewNoteDialog.kt`.
- Vérifié sous Xvfb : greffon (proposition, sélection, création), info-bulles (navigateur, éditeur), menu (extension, renommer). Pas essayé : info-bulles des onglets ; réparer, couleur, retirer depuis le menu.

## Thème sombre, ascenseurs (2026-11-28)

- `ZetteliumTheme` pose une `Surface` (fond et couleur de texte), le style des ascenseurs (épais et visibles) et le menu contextuel assorti. Sans la `Surface`, l'interface restait blanche en sombre.
- Toute nouvelle liste défilante : `ScrollList` / `ScrollColumn` (`ui/Scrollbars.kt`), jamais `LazyColumn`/`verticalScroll` nus. La barre d'onglets a un ascenseur horizontal quand elle déborde.
- Greffons du dépôt de la famille : `../zettelium-plugins/plugins/` (ancien `examples/`).
- Release : dépôt public, Windows = zip portable (`./build-windows.sh`), Linux = AppImage (à faire). Version pas encore décidée.

## Thème unique, pages de réglages, démarrage, aide (2026-11-28)

- Une seule palette colore toute l'application : `appColorScheme(resolvePalette(...), dark)` (`ui/ZetteliumTheme.kt`). Fixer tous les rôles de surface, sinon Material reprend ses mauves. `"material"` = palette "Zettelium". Toujours passer par `resolvePalette` (un thème personnalisé était auparavant ignoré par l'éditeur).
- Réglages : page principale + sous-pages "Éditeur et aperçu" et "Raccourcis" (`SettingsPage`). Ouvrir par `state.openSettings(retour)`.
- Démarrage : `startupMode` (`last_note`, `last_repo`, `home`), fonction pure `initialScreen`.
- Aide : `resources/help/help_{fr,en}.t2t` rendue par `PreviewContent` ; `{{id}}` = raccourci en vigueur. À tenir à jour avec les menus.
- Extension des nouvelles notes = première de `noteExtensions` (sélecteur dans Réglages). Renommer depuis la liste sans extension garde celle de la note.
- Anciens défauts d'ID jamais modifiés (`\d{14}` + `%Y%M%D%h%m%s`) remplacés au chargement ; bouton "Valeur par défaut" sinon.

## Langues (2026-11-28)

- FR, EN, ES, DE dans les quatre portages. Ajouter une chaîne = l'ajouter dans les quatre (un test compare clés et paramètres). Aide : `help/help_{fr,en,es,de}.t2t`.
- Glossaire ES / DE : dépôt = repositorio / Repository ; greffon = complemento / Plugin ; lien entrant = enlace entrante / Backlink ; étiquette = etiqueta / Tag ; sauvegarde = copia de seguridad / Sicherung ; aperçu = vista previa / Vorschau ; réglages = ajustes / Einstellungen ; onglet = pestaña / Tab.
- README en anglais (`README.md`), version française dans `README.fr.md`.

## Release v1.0.0 (2026-11-29)

- `./build-appimage.sh` : AppImage avec JRE Temurin 21 (glibc >= 2.17), infos de mise à jour zsync ; icône `linux/zettelium-desktop.png` (logo, voir 2026-12-03). Publier le `.zsync` avec l'AppImage, release non « prerelease ».
- `./build-windows.sh` : zip portable, revérifié sous Wine (lancement seulement).
- Ajout du lien Zettelium Android dans les README.

## 2026-11-29 : sous-menus et balisage préféré (port d'Android)

- Menu ⋮ de l'éditeur : sous-menus Maintenance et Zettelkasten (à l'essai, absent en aperçu). "Déchiffrer" devient "Retirer le chiffrement de la note".
- Réglage `markup_preference` (txt2tags par défaut, ou markdown) : menu du clic droit, aperçu, coloration, table des matières. L'index (titres) ne change pas.
- En markdown : `*italique*`, `~~barré~~`, `<!-- -->` ; sans `=` `+` `//` `--` `%` `%%%`. La liste reste `- `.
- Aperçu : le titre de niveau 1 de la note liée précède chaque lien Zettelkasten ("Titre - lien"), réglage `preview_link_titles` (activé par défaut).

## 2026-11-29 : tags, greffons en ligne

Icône "123" pour "Insérer un ID", "Insérer un tag" (`ui/TagPickerDialog.kt`), recherche et installation de greffons en ligne (`plugin/PluginCatalog.kt`, `ui/OnlinePlugins.kt`, bouton en mode "gérer" ou liste vide). `jdk.crypto.ec` ajouté aux modules jlink (TLS). Pas de bibliothèque JSON : seules les `download_url` sont extraites.

## 2026-11-29 : onglets désactivables

Réglage `tabs_enabled` : sans onglets, ni barre ni "nouvel onglet", `ensureTab` ne retient que la note courante.

## Images jointes (2026-11-29)

- Logique pure `parser/Attachments.kt` (noms, chemins relatifs, réécriture des liens, plan de renommage), commune aux ports.
- Une image n'est jamais une note (listing et indexation), même avec « tous les fichiers » ; l'éditeur refuse images et contenus avec octet nul.
- Réglages `list_images`, `image_location` (`note`/`media`, `media/` à la racine), `image_naming` (`original`/`id`), `image_max_kb`.
- Renommage : menu du texte sur un lien d'image, ou greffon (`renameImages`) ; liens corrigés dans toutes les notes. Les notes chiffrées ne sont pas corrigées.
- Confirmation par image : « Renommer a en b ? » Oui / Non / Tous (Tous : liste puis dernière confirmation). Échap, Retour ou clic hors du dialogue : rien n'est renommé.

## 2026-12-01 - clavier et clic milieu

- Éditeur : curseur actif à l'ouverture/création d'une note ; Échap ferme la recherche dans la note.
  Ouverture depuis une recherche par contenu : la barre de recherche garde le focus (sinon la frappe
  écraserait le mot trouvé).
- Sélection primaire X11 (`PrimarySelection.kt`) : sélectionner copie, clic milieu colle au point
  cliqué. Éditeur seulement, pas les autres champs.
- Listes (dépôts, fichiers, résultats de recherche) : flèches haut/bas puis Entrée
  (`ListNavigation.kt`) ; Retour arrière remonte d'un dossier dans l'explorateur.
- Vérifié : tests JVM (`KeyboardAndPasteTest`) et vraies frappes/clics sous Xvfb
  (`SKIKO_RENDER_API=SOFTWARE`, `-Dskiko.library.path` vers la distribution).

## 2026-12-02 - clavier dans les dialogues, F11, Ctrl+Maj+P

- Dialogues de liste (greffons, table des matières, liens entrants, tags, sauvegardes, déplacer, choix de greffon, sélecteur de tag) : flèches haut/bas + Entrée via `Modifier.dialogListKeys` + `rowColors` (`ListNavigation.kt`). Dans "gérer" les greffons, Entrée coche/décoche ; dans "Déplacer", Retour arrière remonte. Pas fait : réordonner les greffons au clavier, liste des greffons en ligne.
- Défauts : Table des matières = F11 (ouvre aussi une note sans titre, message "aucun titre"), Aperçu = Ctrl+Maj+P ; les deux restent réattribuables.
- Combinaison inconnue : `KeyChord.isNearMissOfEditKey` (Ctrl+Maj/Alt + A/C/V/X/Y/Z) est traitée dans `Main.kt` avant le champ de texte : raccourci réglé si existant, sinon consommée (Ctrl+Maj+V ne colle plus). Ctrl+Maj+Z (rétablir) et les flèches avec Maj restent natifs.
- Vérifié sous Xvfb : F11 + flèches + Entrée, Ctrl+Maj+P, flèches dans les greffons, Ctrl+Maj+V sans effet. Pas essayé : les autres dialogues au clavier.
- Correctif (même jour) : les touches des dialogues de liste passent aussi par `DialogKeys.handler`, lu par `onPreviewKeyEvent` de la fenêtre (`Main.kt`) : le focus n'est pas toujours dans le dialogue (Tab parcourait l'éditeur, les flèches n'avaient aucun effet). Demande de focus répétée jusqu'à l'obtenir. Vérifié sous openbox avec Tab avant les flèches.

## Logo et minuteur de greffon (2026-12-03)

- Logo : `../logo/zettelium_logo.png` (96 px, noir et blanc), agrandi au plus proche x8 puis réduit
  (Lanczos). Fenêtre : `resources/zettelium.png` (`Window(icon = ...)`), AppImage et .deb :
  `linux/zettelium-desktop.png` (512 px, remplace le SVG), exe Windows : `windows/zettelium.ico` lié par
  `windows/launcher.rc` + `x86_64-w64-mingw32-windres` dans `build-windows.sh` (icône vérifiée par
  `wrestool`). Pour changer le logo, régénérer ces trois fichiers.
- Minuteur de greffon (`plugin/PluginTimer.kt`, `ui/PluginTimerChip.kt`, voir
  `../zettelium-plugins/CLAUDE.md`) : pastille dans la barre de l'éditeur, horloge dans `ZetteliumApp`
  (`PluginTimerTicker`), état dans `ZetteliumAppState.pluginTimer`. Bip par `javax.sound` (repli
  `Toolkit.beep`). Vérifié sous Xvfb avec vrais clics ; son non entendu.
- 374 tests JVM verts (sous `xvfb-run` : hors Xvfb, les tests d'interface échouent faute d'affichage).

- Logo (2026-12-03, suite) : favicon web et icône desktop (fenêtre, AppImage/deb, .ico) = `logo/zettelium_logo_alt.png` (Z dans un cercle, dehors transparent). Icône Android inchangée (logo normal, validée sur le téléphone). L'aide affiche le logo normal et « Zettelium » en tête (élément en tête de la liste qui défile) ; idem en tête des README (`docs/logo.png`).

- Minuteur et greffons (2026-12-03, suite) : clic droit (web : aussi appui long ; Android : appui long) sur le minuteur = insère le temps affiché au curseur, sans pause. Réglages, "Gérer les greffons" : même boîte en mode gestion seule, pour le dépôt des greffons partagés, sinon le dernier dépôt ouvert, sinon le premier. Bouton corbeille (boîte de l'éditeur et des réglages) : confirmation, fichier effacé, réglages du greffon oubliés (désactivé, ordre, couleur). Toujours pas de mise à jour : un greffon installé n'est jamais remplacé.

- Mise à jour des greffons (2026-12-03, suite) : la liste en ligne propose "Mettre à jour" quand le fichier publié diffère du fichier installé (confirmation, écrasement), sauf si les deux ont une date `version: "AAAA-MM-JJ"` et que celle en ligne n'est pas plus récente. Logique : `PluginVersion` (Android/desktop), `PluginCatalog.updateAvailable` (web). Voir zettelium-plugins/CLAUDE.md.

- Noms de fichiers (2026-12-03) : audit espaces/accents. Notes : RAS (config, recherche, liens, renommage, ID). Images : `\p{M}` ajouté aux motifs (chemin d'image, tag, nom généré) pour les accents décomposés NFD (fichiers venus d'un Mac) ; `Attachments.decode` décode `%20`/`%XX` dans `resolve` et au chargement, pour `![](photo%20été.png)`. Un espace brut reste impossible dans `[a b.png]` (lien txt2tags « a » vers « b.png ») et dans `![](a b.png)` ; il passe dans la forme CommonMark `![](<a b.png>)` (groupe `apath`, aussi reconnue par `Attachments.imageRefs` pour le renommage).

## Images : zoom et taille choisie à l'import (2026-12-05)

- Clic (appui sur Android) sur une image de l'aperçu, ou sur une image du navigateur : visionneur plein écran (`ZoomableImageDialog` / `Images.zoomView`). Molette (desktop, web), pincement (Android, web), glisser, double clic = 1x / 2,5x, Échap ou Retour ferme. Android décode à `ImageFiles.MAX_SIDE` (4096) pour le zoom, 2048 dans l'aperçu.
- Desktop : `detectTapGestures` et non `clickable` sur l'image de l'aperçu (le focus pris au clic faisait défiler l'aperçu).
- Image trop lourde : le dialogue affiche poids et dimensions, propose une limite en Ko (préremplie par le réglage) ou un grand côté en pixels (`Attachments.suggestedSide` : 1600 ou les trois quarts). `shrink(..., maxSide)` : un seul redimensionnement (`Attachments.fitSide`) et un seul encodage. Rien n'est mémorisé dans le .ini.
- Vérifié : desktop sous xvfb (ouverture, molette, glisser, Échap), web par CDP (molette, glisser, double clic, pincement tactile, dialogue de taille). Android : compilé et testé, pas essayé sur téléphone.

## Images dans l'éditeur (2026-12-05)

- Réglage `editor_image_preview` (yes/no, non par défaut), à côté des réglages d'images : une ligne réduite à une image (`[chemin]`, `![alt](chemin)`, `Attachments.imageLines`, même règle que l'aperçu) affiche l'image dessous, au plus 240 dp de haut et la largeur du texte. Le texte n'est pas modifié. Un clic/appui ouvre le visionneur plein écran.
- Desktop (`EditorImages.kt`) : `OffsetMapping.Identity` gardé. Le `\n` qui suit la ligne reçoit un `ParagraphStyle` à part ; un paragraphe d'un seul `\n` donne deux lignes vides dans Compose, chacune prend la moitié de la hauteur. Les images sont posées par-dessus le champ (`onTextLayout`). Flèches haut/bas : `Attachments.arrowNearImage` (sans cela, Haut restait bloqué sous l'image). Une ligne d'image en toute fin de note (sans `\n`) n'a pas d'aperçu. Un `ParagraphStyle` sur la ligne elle-même ajoutait des lignes vides parasites (écarté).
- Android (`EditorImageSpan.kt`) : `LineHeightSpan` + `LineBackgroundSpan` sur la ligne, `\n` compris ; posé dans le même passage différé (300 ms) que la coloration ; bitmaps décodés à 1024 px une fois par chemin. Appui : `FlingEditText.imageTapListener`, l'appui est annulé pour l'EditText (ni curseur ni clavier).
- Web : non fait. Le `<textarea>` a une hauteur de ligne unique et `#ed-highlight` doit rester aligné dessus ; la clé est seulement lue et réécrite dans `zettelium.ini` pour ne pas l'effacer.
- Vérifié : desktop sous xvfb (image affichée, frappe au-dessus, flèches, clic sur le texte, clic sur l'image). Android : compilé et testé, pas essayé sur téléphone.

## Gestion des images et orphelines (2026-12-06)

- Menu ⋮ de l'éditeur, Maintenance, "Gérer les images" : onglet "Cette note" (effacer une image à la fois : la ligne de lien est retirée du texte par `applyNewText`, donc annulable, et le fichier est effacé) et onglet "Orphelines" (dépôt, aucune case cochée d'avance, confirmation avec nombre et Ko). Menu du dépôt : "Images orphelines". Android (`ImageManager.kt`, `ImageAudit.kt`, `scanImagesAndNotes`) et web (`image-manager.js`) ont le même outil.
- Effacement définitif, après confirmation. Détection volontairement prudente (`Attachments.mentionedImageNames` : un nom d'image cité n'importe où, même sans lien ou après une espace, compte comme utilisé). Fichiers réels analysés (pas l'index), `backups/` et `plugins/` ignorés. Notes chiffrées ou illisibles comptées, avertissement affiché.
- Correctif d'images décalées dans l'éditeur : Android, `EditorImageSpan` implémente `UpdateLayout` (sinon les lignes ne sont pas remesurées à la pose du span) ; desktop, l'overlay attend que le layout porte tous les `ParagraphStyle`.
- Vérifié : desktop sous xvfb (dialogue, effacement d'une image, orphelines, cases, confirmation) ; web par CDP sur un dépôt OPFS ; Android : compilé et testé, pas essayé sur téléphone.

## Très gros fichiers (2026-12-08)

- Cause de la lenteur à la frappe (note de 90 000 mots, 500 Ko) : le `BasicTextField` remet TOUT le texte en page à chaque frappe (Skia `Paragraph.layout`, environ 100 ms de CPU par touche mesurés sous Xvfb, contre 24 ms pour une note courte). La coloration n'y est pour rien : réglage `syntax_highlighting` (Réglages > Éditeur) pour la couper, et au-delà de 100 000 caractères la coloration du champ Compose est limitée à la zone visible.
- Mesure fiable : taper lentement (`xdotool type --delay 150`) et lire le CPU du processus (`/proc/PID/stat`). Taper vite masque le coût (Compose regroupe les touches en une image).
- Aperçu : l'analyse complète (`Txt2TagsParser`, 400 ms) n'est plus faite qu'en mode aperçu ; liens et table des matières sont allégés (TOC différée de 500 ms sur gros texte).
- Option expérimentale `large_note_editor` (désactivée par défaut, Réglages > Éditeur, redémarrage requis) : au-delà de 100 000 caractères, `LargeTextEditor.kt` remplace le champ par un `JTextPane` dans un `SwingPanel` (mise en page paragraphe par paragraphe, environ 26-30 ms par touche). La valeur Compose reste la source de vérité ; coloration ligne par ligne (les blocs de code ne sont pris en compte qu'à l'ouverture), pas d'images dans l'éditeur.
- Un composant Swing passe AU-DESSUS des menus et dialogues Compose : `main()` pose `compose.layers.type=WINDOW` quand l'option est active (vérifié sous Xvfb ; `compose.interop.blending` n'aide pas). Conséquences : menus/dialogues dans leurs propres fenêtres, focus clavier rendu à la zone Compose à l'ouverture de la recherche (`findSkiaLayer`), raccourcis réglables relayés par un `KeyListener` (`state.runShortcut`), Ctrl+Z/Y vers `EditorUndoStack`.
- Non vérifié : sur écran réel (GPU, compositeur), fermeture d'un menu Compose par un clic dans l'éditeur Swing, coins noirs des menus sans compositeur.

## Réglages ajoutés (2026-12-08)

- `large_note_editor` : activé par défaut (n'est plus expérimental), décochable ; les menus/dialogues Compose masquent l'éditeur Swing (copie figée via `Robot`) ; Compose reprend parfois le focus AWT, d'où `keepFocus` dans `LargeTextEditor`. Plus de `compose.layers.type=WINDOW`.
- `auto_save` / `auto_save_minutes` (défaut non / 5) : boucle dans `EditorScreen`, jamais en cas de conflit disque.
- `software_rendering` : pose `skiko.renderApi=SOFTWARE` dans `main()` (redémarrage requis ; l'env `SKIKO_RENDER_API` reste prioritaire).
- `editor_toolbar` : barre H1-H3, B, I, U, S, commentaire, liste, case, indentation, date (boutons non focalisables), en bas de l'éditeur juste au-dessus des onglets.
- Tabulations : `showTabs`/`TabsOnlyTransformation` (`SyntaxHighlighting.kt`) les affichent en `→` (même longueur, `OffsetMapping.Identity` reste valide) ; éditeur Swing non concerné (pas de carré).
- Retour aperçu vers édition : `PreviewSourceMap.sourceOffsetOfBlock` retrouve la ligne source du premier bloc visible (recherche du début de son texte, les blocs n'ont pas de position) ; le curseur y va et la vue s'aligne dessus.
- Non vérifié sur le poste d'Alan : tout ce qui précède (testé sous Xvfb seulement).

## Graphe local des liens (2026-12-08)

Port de `zettelium-android/.../graph/NoteGraph.kt` (copie identique, package `com.zettelium.app.graph`, + `NoteGraphTest`, 10 tests) et de `ui/GraphScreen.kt` -> `ui/GraphDialog.kt` (dialogue Compose : `Canvas` avec glisser = deplacer, molette = zoom, clic = ouvrir, double-clic/appui long = recentrer ; vue arbre ; profondeur 1-3 ; cadrage initial automatique). Entree "Graphe des liens" dans le menu ⋮ de l'editeur (visible aussi en apercu), chaines `graph.*` + `editor.graph` dans les 4 `Messages_*.properties`. Les liens sont lus dans le contenu des notes (l'index desktop n'a pas de table de liens), hors thread UI. Compile et tests OK (`:app:compileKotlin`, `:app:test`) ; rendu graphique NON verifie (limite habituelle de ce projet).

## TOC épinglée, clavier (2026-12-10)

- Épingle dans la fenêtre de la table des matières : `toc_pinned` (config.ini), `PinnedTocPanel` à droite de la note (comme writhdeck). F11 / bouton TOC masquent ou réaffichent le panneau (`ZetteliumAppState.tocHidden`, non persisté). Rien n'y prend le focus ; surtout pas de `dialogListKeys` (il détourne les touches de toute la fenêtre). Pas de navigation clavier dans le panneau.
- `PreviewContent` ne transmet pas `Modifier.weight` à sa racine : poser le poids sur une boîte.
- Sélecteur de lien : flèches + Entrée. Mot de passe (ouverture et chiffrement) : champ actif, Entrée valide.
- Vérifié sous Xvfb : épingle, clic, désépinglage, aperçu, gros fichier, lien au clavier, déverrouillage. Pas essayé : dialogue "Chiffrer la note".

## Nombre de notes par dépôt / dossier (2026-12-17)

- `FileRepositoryAccess.countNotes` : parcours des noms seulement (jamais le contenu), total récursif par dossier, images et `backups/` exclus. `ZetteliumAppState.folderCounts` / `refreshFolderCounts` (hors thread d'interface), rafraîchi à l'ouverture de l'accueil et du navigateur.
- Affiché à droite de chaque dépôt et de chaque dossier, info-bulle `browser.folderCountTooltip`. Test : `FileRepositoryAccessTest.countNotesIsRecursiveAndSkipsImagesAndBackups`. Rendu non vérifié visuellement.

## Teinte, favoris partagés, ouverture rapide, balisage personnalisé (2026-12-18)

- **Teinte par ancienneté** : opacité du nom de la note selon la DERNIÈRE MODIFICATION (pas la création) : 1 / 0,65 / 0,45 / 0,3 avec trois seuils en jours réglables (défaut 7, 30, 180) et un interrupteur. Clés `age_tint`, `age_day1..3` (exportées dans la config durable). Fond distinct pour les favoris (`primaryContainer` 40 % ; web `.file-item-fav`).
- **Favoris dans le dépôt** : `zettelium.json` à la racine de chaque dépôt, `{"version":1,"favorites":["chemin/relatif.txt"]}`, source de vérité. Clés inconnues conservées, fichier illisible jamais écrasé, masqué des listes, synchronisé à l'ouverture du dépôt, créé depuis les favoris locaux s'il manque. Pas de tombstone : retirer un favori = relire puis réécrire. Les caches locaux restent (config.ini / SharedPreferences / IndexedDB).
- **Ouverture rapide** Ctrl+Maj+O (desktop et web).
- **Balisage personnalisé** (`markup_preference = custom`) : objet global `CustomSyntax.active` lu par le parseur, la coloration, la TOC et les menus de format. Table : gras, italique, souligné, barré, mono, caractère de titre (préfixe `## T` ou encadré `== T ==`), préfixe de commentaire. Listes, tableaux, liens, images, blocs de code restent txt2tags (changer les marqueurs de liste collisionne avec `#`, `+`, `:`, cases à cocher, indentation). Table invalide (espace, doublon, titre de plus d'un caractère) : mode désactivé + erreur dans les réglages. Stockage `custom_syntax`, champs séparés par `¦` (U+00A6, jamais la tabulation : elle casse le .ini). Une même copie du fichier `CustomSyntax` sur chaque port ; tests `CustomSyntaxTest` (web : `test/cases.js`).
- **Menu Maintenance** : « Informations » (taille, dernière modification) et « Supprimer la note » (confirmation, retrait des favoris/index/onglets, fermeture de l'éditeur).
- Non vérifié à l'écran ni sur un vrai Nextcloud pour la synchro des favoris.
- Fichiers : `ui/NoteAge.kt` (`AgeTintSettings`), `data/storage/RepoSettingsFile.kt`, `parser/CustomSyntax.kt`. Réglages dans `AppConfigState` (`ageTintSettings()`).
- AppImage : `AppRun` écrit le rapport de crash JVM sur le Bureau (`zettelium_hs_err_<pid>.log`), sans core dump (`-XX:-CreateCoredumpOnCrash`). Un SIGBUS à la fermeture de session (AppImage démontée avant `exit()`) est un effet, pas une cause.

## Niveau de greffon, zoom, sélecteur de fichiers, recherche par nom (2026-12-26)

- **Greffons trop récents** : `plugin/PluginApi.kt` (`CURRENT` = 7), voir `../zettelium-plugins/CLAUDE.md`. Résultat
  `PluginOutcome.NeedsNewerApp`, message par `ZetteliumAppState.notice` (dialogue dans `ZetteliumApp`).
- **Taille de l'interface** : `ui/UiScale.kt`, clé `ui_scale` (0,8 à 3 ; locale à la machine, absente de
  `zettelium.ini`), curseur dans Réglages > Thème, appliqué au relâchement. C'est `LocalDensity` qui est
  multiplié ; un `SwingPanel` doit recevoir `LocalNativeDensity` (sinon il est mal placé), et la police de
  l'éditeur Swing est multipliée à part. La fenêtre initiale est agrandie d'autant.
- **Sélecteur de fichiers** : `ui/FilePickerDialog.kt` remplace tous les `JFileChooser` (dossier de dépôt, image,
  police). Ne pas réintroduire `JFileChooser`.
- **Recherche** : le mode Nom ne lit plus aucune note (`Indexer.listNames`), le mode Contenu lit les fichiers
  seulement quand une requête est saisie (hors du thread d'interface, 250 ms après la dernière frappe,
  interrompu par la frappe suivante). L'index complet n'est construit que pour #Tag et Sans ID. Contrepartie :
  en mode Nom, le titre sous le nom n'apparaît que pour les notes déjà indexées. Mesuré sur 15 000 notes :
  0,6 Mo lus par nom, 33 Mo par contenu (toutes les notes, une fois).
- Vérifié sous Xvfb : sélecteur (ajout d'un dépôt), zoom 1,3 et 1,5, curseur, grosse note zoomée, message du
  greffon, recherches. Pas essayé : écran HD réel, Windows, sélecteur d'image et de police à l'écran.

## Paquet Debian (2026-12-26)

- `./build-deb.sh` : `/usr/lib/zettelium-desktop` (jars + JRE Temurin 21), `/usr/bin/zettelium-desktop`, icône, `linux/zettelium-desktop.desktop`.
  Pas le `packageDeb` de jpackage (son lanceur exécute `dpkg -S`, voir 2026-11-27). Version lue dans `packageVersion`.
- `linux/fetch-jre.sh` : téléchargement du JRE partagé avec `build-appimage.sh`.
- `StartupWMClass=com-zettelium-app-MainKt` (vérifié par `xprop`) : la fenêtre est rattachée à l'entrée de menu.
- Vérifié : installation par `apt` sur Ubuntu 24.04, lancement sous Xvfb, désinstallation. Pas vu dans un vrai menu de bureau.

## Fichier en argument, remplacer, sans distraction, version (2026-12-30)

- `zettelium-desktop fichier.md|.t2t|texte` : note d'un dépôt connu (extension reconnue) ouverte dans ce dépôt, sinon `Screen.Editor(EXTERNAL_REPOSITORY_ID, nom)`. Dépôt fictif jamais enregistré : pas d'index, d'onglet, de dernière note, de favoris, de greffons, d'images, de sauvegardes. Toute nouvelle fonction de `EditorScreen` qui touche le dépôt doit tester `external`. Lecture/écriture par `PlainTextFile` (encodage, BOM, CRLF, permissions, liens symboliques). Balisage selon l'extension (`markupFor`).
- Rechercher et remplacer (`SearchReplaceBar`, Ctrl+H) ; Ctrl+H est pris avant le champ de texte dans `Main.kt`, qui le consommerait sinon.
- Mode sans distraction : Ctrl+Maj+D, menu ⋮, sortie par Échap ou le bouton ; réglage `distraction_margin_factor`.
- Version et date dans l'aide : `appVersion` / `appReleaseDate` de `app/build.gradle.kts`, à mettre à jour à chaque publication.

## Greffons hors note (2026-12-30)

Liste ouverte depuis tous les écrans, champ `Plugin.scope` : voir `../zettelium-plugins/CLAUDE.md`. Hors éditeur : `ui/GlobalPlugins.kt` ; vérifié sous Xvfb.
