# Zettelium Desktop — plan d'action

Portage Linux desktop de [`zettelium-android`](../zettelium-android/) (application de
Zettelkasten en syntaxe txt2tags, dépôts multiples, liens/backlinks, recherche) en
Kotlin/Compose for Desktop (JVM), sur le même principe de portage que `zettelium-web`
(voir son `PLAN.md`/`CLAUDE.md` pour le format/ton attendu — ce document l'imite
délibérément).

Contexte : une étude de faisabilité (2026-08-03, voir la section "Étude de faisabilité"
de l'ancien `CLAUDE.md`, maintenant remplacée par le journal "Statut" de ce même fichier)
avait conclu qu'un vrai Compose Desktop serait probablement *plus léger* qu'une page web
dans Chrome (le coût fixe de Chrome — ~950 Mo rien que pour exister — dépasse largement
le coût d'un runtime JVM+Skiko). Cette étude ne tranchait pas si le travail de portage
valait le coup par rapport à réutiliser `zettelium-web` tel quel — décision de lancer le
portage prise explicitement par l'utilisateur le 2026-08-24 ("regarde ce portage
zettelium-desktop fais tout ce que tu peux cela m'intéresse").

---

## 1. Décisions d'architecture

Décisions arrêtées avant le début de l'implémentation, à appliquer sans les remettre en
cause (documentées ici avec leur pourquoi, comme le veut la convention de la famille).

| Sujet | Décision | Justification |
|---|---|---|
| Build | Kotlin JVM + Compose Multiplatform for Desktop (`org.jetbrains.compose`), module unique `:app` | Cohérent avec la structure `:app` de zettelium-android ; pas besoin de multiplateforme réelle (mobile+desktop dans un même module), juste desktop |
| Package | `com.zettelium.app` (identique à zettelium-android) | Permet de copier-coller le code pur sans changer une seule ligne de `package`/`import` — les modules parseur/crypto/eval/formatage sont portés à l'identique, voir section 4 |
| Réutilisation de code | Copie directe (pas de dépendance de module) des fichiers JVM purs de `zettelium-android` déjà vérifiés zéro-import `android`/`androidx` | Même principe que zettelium-android vis-à-vis de writhdeck-android, zettelium-web vis-à-vis de writhdeck-web : réutilisation par copie/adaptation, jamais par dépendance de module entre projets frères |
| Recherche/index | Index **en mémoire** (Map/liste Kotlin), reconstruit incrémentalement par comparaison de `lastModified`, jamais de base SQL/Room | Même choix que `zettelium-web` (PLAN.md section 2, "Recherche") : Room+KSP sur JVM desktop pur est une complexité de build disproportionnée par rapport au gain ; la taille réelle des dépôts (~360 fichiers en usage réel Android) est triviale à indexer en mémoire à chaque lancement sur un JVM desktop |
| Stockage | `java.io.File` direct — PAS de SAF (contrainte spécifique Android, absente sur un JVM desktop qui a un accès disque normal) | SAF (`DocumentFile`/`ACTION_OPEN_DOCUMENT_TREE`) répond à une contrainte de sandboxing Android sans équivalent sur Linux desktop ; `java.io.File` est le mécanisme natif et suffisant |
| Sélection de dossier | `javax.swing.JFileChooser` (`DIRECTORIES_ONLY`) | Le plus simple, déjà disponible dans le JDK sans dépendance supplémentaire — pas besoin d'AWT/Swing avancé pour un simple sélecteur de dossier |
| Dépôts multiples | Liste de dossiers racine enregistrés (chemins absolus), persistée localement (voir section 3) | Même modèle que les 2 autres ports, adapté : pas d'URI/permission à revalider (contrairement à SAF/File System Access API), le chemin absolu EST la référence stable |
| Sous-dossiers / dossiers réservés | Navigation dans les sous-dossiers comme Android/web ; `backups/` et `plugins/` restent des noms de sous-dossiers réservés/exclus de la navigation, même si les greffons ne sont pas encore exécutables ici | Cohérence avec les 2 autres ports — un dépôt partagé entre plateformes ne doit jamais voir apparaître ces dossiers techniques comme des notes normales |
| Éditeur | `TextField`/`BasicTextField` Compose standard — PAS de composant virtualisé façon `FlingEditText` | `FlingEditText` répond à une contrainte de performance Android (gros documents sur mobile) absente ici ; les notes zettelkasten restent de taille modeste |
| Coloration syntaxique / aperçu | Reportées à une phase ultérieure (Phase 3), texte brut acceptable en phase 1-2 | Priorité de cette session : un round-trip lecture/édition/écriture qui fonctionne, pas la parité visuelle |
| Config durable | Même convention `.ini` que les 2 autres ports (`IniConfigStore` porté), écrite via `java.io.File` dans le dépôt primaire (premier dépôt enregistré) | Cohérence multi-plateforme du même dépôt de notes — un `zettelium.ini` écrit par Android/web doit rester lisible par le port desktop et réciproquement pour les clés communes |
| Config locale (registre des dépôts) | Fichier séparé (`~/.config/zettelium/config.ini`, même format IniConfigStore), car il doit exister **avant** qu'un dépôt soit ouvert | Contrairement à Android (Room+SharedPreferences) ou web (IndexedDB), rien ne "précède" le choix d'un dépôt sur un JVM desktop tant qu'on n'a pas de base — un fichier de config utilisateur standard (XDG) joue ce rôle |
| Greffons JS | Hors périmètre MVP à l'origine, **comblé au round 11** via GraalJS (voir CLAUDE.md) | `plugin/PluginHost.kt` (Android) dépend de `app.cash.quickjs:quickjs-android`, une AAR Android non résolvable sur JVM desktop pur — GraalJS (`org.graalvm.polyglot:js`) tourne sur ce JDK 21 standard, sans image native |

---

## 2. Modèle de données

Classes de données simples (`data class`), sans annotation Room — l'index est en mémoire,
pas en base (décision ci-dessus). Voir `app/src/main/kotlin/com/zettelium/app/data/`.

```
Repository
  id: String (uuid généré à l'ajout, comme côté web — jamais le chemin lui-même,
      pour ne pas avoir à réécrire les clés d'un index/favori si le dossier est
      renommé/déplacé)
  rootPath: String (chemin absolu — LA référence stable sur un JVM desktop, pas
      de handle/permission à revalider entre deux lancements contrairement à
      SAF/File System Access API)
  displayName: String
  order: Int
  colorTag: String?         -- couleur d'identification, hex #RRGGBB
  includeExtensionInLinks: Boolean

Note (= NoteIndexEntry ailleurs dans la famille — une projection en mémoire,
      JAMAIS la source de vérité, reconstructible par réindexation)
  repositoryId: String
  path: String              -- relatif à la racine du dépôt, séparateurs '/' normalisés
  fileName: String
  folderPath: String
  title: String             -- 1er titre trouvé, sinon 1er paragraphe, sinon fileName
  zkId: String?
  tags: Set<String>
  lastModified: Long        -- File.lastModified(), pour le cache incrémental

Link (backlink, dérivé, jamais persisté)
  repositoryId: String
  fromPath: String
  toZkId: String
  rawTarget: String
```

Comme sur les 2 autres ports : **les fichiers texte du dépôt sont la seule source de
vérité.** L'index en mémoire (`Indexer`, tenu par `ZetteliumAppState`) est une
**projection reconstructible** — jamais de donnée métier critique gardée uniquement en
mémoire.

---

## 3. Config locale vs config durable

Deux fichiers `.ini` distincts, tous deux via `IniConfigStore` (le format seul, porté
tel quel — voir section 4) :

- **`~/.config/zettelium/config.ini`** (`AppConfig`, `data/storage/AppConfig.kt`) : le
  registre des dépôts eux-mêmes (liste `Repository` complète, encodée en lignes
  tabulées dans une seule valeur `.ini` — `IniConfigStore` échappe déjà `\n`, donc ce
  blob multi-lignes survit intact au round-trip) + réglages globaux (extensions
  reconnues, motif/format d'ID, tri). C'est la source de vérité utilisée au démarrage —
  rien d'autre ne sait où sont les dépôts.
- **`<dépôt primaire>/zettelium.ini`** (`DurableConfigStore`) : export best-effort des
  réglages globaux (pas la liste des dépôts, qui n'a pas de sens à exporter — ce serait
  un chemin d'un autre poste) dans le premier dépôt par ordre d'affichage, pour qu'une
  réinstallation retrouve ses réglages en ré-ajoutant simplement ce dossier. Silencieux
  si le dépôt primaire n'existe pas encore ou n'est plus accessible.

---

## 4. Réutilisation concrète de zettelium-android

Fichiers copiés **à l'identique** (package `com.zettelium.app.*` déjà identique, zéro
changement de `package`/`import` nécessaire) — confirmés zéro-import `android`/`androidx`
avant copie :

- `crypto/NoteCrypto.kt`
- `parser/Txt2TagsAst.kt`, `Txt2TagsChecklist.kt`, `Txt2TagsInline.kt`,
  `Txt2TagsParser.kt`, `Txt2TagsRegexes.kt`, `Txt2TagsSummary.kt`, `Txt2TagsToc.kt`,
  `ZettelkastenLinks.kt`
- `ui/SExprEval.kt`, `RpnEval.kt`, `MathExprEval.kt`, `InfixEval.kt` (évaluateurs de
  calcul — 3 notations + dispatch)
- `ui/EditorSearch.kt`, `EditorFormatting.kt`, `EditorUndoStack.kt`,
  `EditorColorSchemes.kt`
- `data/storage/TagExtractor.kt`, `IniConfigStore.kt` (le FORMAT ini uniquement — le
  mécanisme d'accès disque autour est propre à ce port, voir `FileRepositoryAccess.kt`)
- Tests JVM purs correspondants, portés à l'identique (même noms de fichiers/classes,
  filet de sécurité contre une régression de portage) : `NoteCryptoTest`,
  `Txt2TagsChecklistTest`, `Txt2TagsInlineTest`, `Txt2TagsParserTest`,
  `Txt2TagsSummaryTest`, `Txt2TagsTocTest`, `ZettelkastenLinksTest`,
  `EditorFormattingTest`, `EditorSearchTest`, `EditorUndoStackTest`, `InfixEvalTest`,
  `MathExprEvalTest`, `RpnEvalTest`, `SExprEvalTest`, `TagExtractorTest`,
  `IniConfigStoreTest`.

Fichiers **volontairement pas repris tels quels** :

- `ui/EditorFonts.kt` (résolution de police Android-spécifique, `Typeface.create` contre
  `fonts.xml` du système) — remplacé par une liste des 4 familles génériques déjà
  fournies par Compose (`FontFamily.Monospace/.SansSerif/.Serif/.Cursive`), même esprit
  (une poignée de choix, pas un gestionnaire de polices personnalisées) mais mécanisme
  entièrement différent, adapté à ce qu'offre Skia/Compose Desktop nativement.
- `plugin/PluginHost.kt` — **hors MVP**, voir section 1 et 6.

Fichiers **non réutilisables, réécrits comme classes simples** (annotations Room +
`Context` Android) : `data/Note.kt`, `Repository.kt`, `Link.kt`, `NoteFts.kt`,
`AppDatabase.kt`, `*Dao.kt` → voir section 2.

Fichiers **nouveaux**, sans équivalent direct dans les autres ports (ou équivalent trop
spécifique à sa plateforme pour être copié) :

- `data/storage/FileRepositoryAccess.kt` — accès disque `java.io.File` (lister/lire/
  écrire des notes, navigation par dossier, sauvegardes horodatées), équivalent du
  `SafRepositoryAccess.kt` Android/`fsa.js` web mais pour `java.io.File` direct.
- `data/storage/Indexer.kt` — index en mémoire, cache par `lastModified`, réindexation
  forcée si le motif d'ID change (même précaution que les 2 autres ports, rounds
  12/12bis Android).
- `data/storage/AppConfig.kt` — registre local des dépôts + réglages globaux (voir
  section 3).
- `ui/AppState.kt`, `ZetteliumApp.kt`, `RepositoryPickerScreen.kt`, `BrowserScreen.kt`,
  `EditorScreen.kt` — UI Compose Desktop, écrite spécifiquement pour ce port (pas de
  bibliothèque de navigation Compose, un simple `sealed class Screen` + `when`).
- `ui/PreviewScreen.kt`, `ui/SearchScreen.kt`, `ui/TagBrowserPanel.kt`,
  `ui/BacklinksPanel.kt`, `ui/SettingsScreen.kt`, `ui/SyntaxHighlighting.kt`,
  `i18n/Strings.kt` — round 2 (Phases 3-6). `ui/MoveNoteDialog.kt` (sélecteur dépôt/
  sous-dossier pour déplacer une note), `ui/ColorPickerDialog.kt`
  (`RepositoryColorPickerDialog`, palette fixe de 8 teintes pour la couleur de dépôt —
  PAS la roue teinte/saturation Android, réservée là-bas aux thèmes d'éditeur perso, hors
  périmètre ici), `ui/BackupRestoreDialog.kt` (liste des sauvegardes horodatées d'une
  note) — round 4, audit de fidélité. `PreviewScreen.kt`/`SyntaxHighlighting.kt`
  reprennent le même DÉCOUPAGE/la même LOGIQUE de reconnaissance que leurs équivalents
  Android (même banque de regex `Txt2TagsRegexes`, même structure de rendu AST → UI),
  mais réécrits avec un mécanisme Compose Desktop idiomatique (pas de copie littérale —
  `ClickableText`/`AnnotatedString` natifs plutôt qu'`Editable`/spans façon `TextView`,
  `VisualTransformation` plutôt que mutation directe d'un widget natif). `data/storage/
  LinkRepair.kt` est en revanche un port fidèle de la LOGIQUE optimisée round 16 Android
  (un seul scan de contenu par note), adapté à `java.io.File`/pas de coroutines/pas de
  `Context`.

---

## 5. Gaps connus (hors périmètre de cette session, à documenter et ne pas oublier)

Gaps encore ouverts après le round 6 (voir CLAUDE.md "Statut") :

- **Greffons JS** : comblé au round 11 (`plugin/PluginHost.kt`, GraalJS) — voir CLAUDE.md.
- **Chiffrement de note (`NoteCrypto`)** : le module pur est porté et testé, mais rien
  dans l'UI ne l'utilise encore (pas de dialogue mot de passe, pas de détection à
  l'ouverture) — reporté à une phase ultérieure, confirmé encore au round 4.
- **Raccourcis d'application** : non commencés, reporté encore une fois (même raison que
  les greffons JS ci-dessus). Pas d'équivalent direct desktop aux raccourcis dynamiques
  Android (`ShortcutManagerCompat`) ; une entrée `.desktop` XDG statique serait la piste
  la plus simple si demandé, à évaluer avec l'utilisateur plutôt que supposé utile.
- **Aperçu image** : `PreviewScreen.kt` décode les images locales de façon SYNCHRONE — à
  revisiter si un usage réel révèle des images volumineuses qui bloquent perceptiblement
  la composition.
- **`repairAllLinks`/`findBacklinks` scannent tout le dépôt à la demande** (pas de cache) :
  acceptable à l'échelle documentée (~360 fichiers). L'indicateur de chargement pendant
  la réparation (gap identifié par l'audit round 4) est comblé au round 5, voir
  ci-dessous.
- **Pas de création/édition de thème de couleurs personnalisé** (audit round 4, Moyen) :
  Android (`EditorThemesScreen.kt`, `ColorPickerDialog.kt` — roue teinte/saturation)
  permet de dupliquer/modifier/créer une palette d'éditeur ; desktop ne propose qu'un
  choix figé parmi les 8 palettes de `EDITOR_COLOR_SCHEMES` + "material". Surface UI
  significative (liste + éditeur à onglets sombre/clair + sélecteur de couleur), reporté
  faute de temps ce round — le sélecteur de couleur AJOUTÉ ce round
  (`ColorPickerDialog.kt` desktop) est volontairement une palette FIXE de 8 teintes pour
  la couleur de DÉPÔT (équivalent de `RepositoryColorTag.kt` Android), pas la roue
  teinte/saturation pour un thème d'éditeur personnalisé — les deux besoins sont
  distincts côté Android, seul le premier est comblé ici.
- **Sauvegarde automatique (autosave) absente** (audit round 4, Moyen) : réglage +
  minuteur débouncé présents côté Android (désactivés par défaut depuis son round 3) —
  pas d'équivalent desktop, même désactivé par défaut. Reporté : le round a priorisé les
  opérations de fichier/mise en forme/calcul (gaps Majeur d'une fonctionnalité TOTALEMENT
  absente) avant ce gap Moyen (une fonctionnalité que l'utilisateur Android lui-même a
  demandé de désactiver par défaut).
- **Indicateur de correspondance motif/format d'ID** (audit round 4, mineur) : Android
  affiche explicitement si l'ID généré correspondrait au motif de détection configuré ;
  `SettingsScreen` desktop affiche seulement l'ID généré (`settings.idPreview`), sans
  cette comparaison — polish visuel, pas comblé ce round.
- **`NoteFavoritesStore.rekey` était absent, comblé au round 4** — câblé dans
  `ZetteliumAppState.onNoteRenamed`/`onNoteMoved`, maintenant que renommer/déplacer une
  note existe.

- **Réordonnancement des dépôts par glisser-déposer** (Android round 44) : `Repository.order`
  existe et est déjà utilisé pour trier la liste (`RepositoryPickerScreen`), mais rien ne
  permet de le RÉÉCRIRE ici (Android l'a via `detectDragGesturesAfterLongPress` sur le nom
  du dépôt) — reporté, pas demandé explicitement ce round.
- **Rename-from-editor absent** : Android propose "Renommer" directement dans le menu "⋮"
  de l'éditeur (pas seulement depuis le navigateur) ; desktop n'a le renommage que dans
  `BrowserScreen`/`RepositoryPickerScreen` — pas ajouté ce round (repéré en portant la
  structure de la barre d'appli de l'éditeur round 6, mais hors du périmètre demandé
  explicitement : toc/backlinks/aperçu/enregistrer + menu "⋮", pas de nouvelle action).

Gaps comblés au round 6 (retirés de cette liste, gardés en note pour l'historique — voir
CLAUDE.md round 6) : demande explicite de l'utilisateur (répercuter les derniers
changements Android + corriger un bug de taille de titre + aligner la barre d'appli de
l'éditeur sur Android). **Barre d'appli de l'éditeur alignée sur Android** : icônes TOC/
backlinks (avec badge de comptage)/aperçu/enregistrer directement visibles, tout le reste
(annuler/rétablir, rechercher, insérer ID/lien, suivre le lien, aller à l'ID, mise en
forme, sauvegardes horodatées) replié dans un seul menu "⋮" — remplace l'ancienne rangée
d'icônes toutes visibles en permanence. **Table des matières (TOC) enfin exposée dans
l'UI** (`TocPanel.kt`, gap Moyen du round 4 comblé : `Txt2TagsToc.kt` était porté/testé
depuis le round 1 sans jamais avoir de panneau). **Bug de rendu des titres corrigé** :
un `BasicTextField` Compose Desktop applique une `lineHeight` ABSOLUE et UNIFORME
calculée depuis la taille de police de BASE, contrairement à un `TextView` Android natif
qui agrandit sa propre hauteur de ligne par ligne — un titre de niveau 1 (`1.5em`, le plus
gros) se retrouvait donc compressé dans une boîte de ligne trop courte quand
`editorLineSpacing` était proche de 1.0, apparaissant plus petit/tassé qu'un titre de
niveau 3, à l'envers de la hiérarchie voulue (voir `SyntaxHighlighting
.maxHeadingSizeProportion`, plancher dynamique appliqué à la `lineHeight` de
`EditorScreen`). **Mode aperçu rendu GLOBAL** (`AppConfigState.previewModeEnabled`, gap
Android round 44 comblé : c'était un `remember` local à l'éditeur, réinitialisé à chaque
note). **Écriture de note rendue atomique** (`FileRepositoryAccess.writeNote`,
fichier temporaire + `Files.move(ATOMIC_MOVE)` — inspiré d'Android round 42, mais EN
MIEUX : `java.io.File` direct n'a pas la contrainte SAF qui empêchait Android d'atteindre
une vraie atomicité). **Confirmation avant de retirer un dépôt** (Android round 43, un tap
malencontreux ne retirait auparavant AUCUNE confirmation). **`#tag` cliquable en aperçu**
(Android round 45 : nouveau type `HashTag` dans l'AST, regex `Txt2TagsRegexes.hashTag`
PARTAGÉE avec `TagExtractor` — jamais un tag cliquable qui listerait des résultats
différents de ce qui est indexé — navigue vers `SearchScreen` en mode #Tag pré-rempli).
**Tri "favoris d'abord" dans la recherche** (Android round 45, bouton étoile bascule dans
la barre d'appli de `SearchScreen`, visible dans tous les modes/portées). **Non porté
depuis Android round 45/46** (substring/FTS4-prefix) : la recherche desktop scanne déjà
par sous-chaîne Kotlin (`.contains`), jamais concernée par les limites SQLite FTS4
d'Android — vérifié avant de conclure "rien à faire", pas supposé.

Gaps comblés au round 5 (retirés de cette liste, gardés en note pour l'historique — voir
CLAUDE.md round 5) : demande directe de l'utilisateur après usage réel de l'appli
("il manque encore trier les notes... menu 3 points sous android... couleurs"), pas un
audit systématique cette fois. **Tri des notes exposé dans la barre d'outils du
navigateur** (icône Trier + menu Nom/Dernière modification avec coche, en plus du
réglage déjà existant dans Réglages — Android l'expose aux deux endroits, desktop
n'avait que le second). **Options du dépôt consolidées en un seul bouton "⋮"**
(`RepositoryOptionsDialog`, porte fidèlement le dialogue Android du même nom) :
renommer le dépôt, réparer les liens (avec indicateur de chargement — comble aussi le
gap "pas de spinner" du round 4), et bascule "inclure l'extension dans les liens"
(`Repository.includeExtensionInLinks` existait comme champ de données depuis le round 1
mais n'avait jamais eu la moindre UI — trouvé en comparant directement au vrai
`BrowserScreen.kt` Android). Remplace l'icône clé à molette isolée qui n'exposait que la
réparation de liens. **Palette de couleurs de dépôt corrigée pour matcher Android
exactement** (`REPOSITORY_COLOR_SWATCHES` utilisait les 8 teintes Material 500
standard, visuellement proches mais différentes des 8 valeurs hexadécimales réelles de
`RepositoryColorTag.kt` Android — trouvé en comparant les deux fichiers directement, pas
juste en confirmant que "la fonctionnalité existe").

Gaps comblés au round 4 (retirés de cette liste, gardés en note pour l'historique — voir
CLAUDE.md round 4 pour le détail complet et l'audit de fidélité section 7) :
**opérations de fichier sur une note** (renommer/déplacer/dupliquer/supprimer avec
confirmation, `FileRepositoryAccess`/menu "⋮" par ligne dans `BrowserScreen`,
`MoveNoteDialog.kt`), **menu "Mise en forme" de l'éditeur** (`EditorFormatting` câblé :
titres H1-H3/gras/italique/souligné/barré/commentaire/liste/case à cocher/indenter/
désindenter/date/suivre le lien/aller à l'ID), **évaluation de calcul câblée**
(`MathExprEval`/`SExprEval`/`RpnEval`/`InfixEval`), **continuation de liste à l'Entrée**
(`EditorFormatting.continueListOnNewline`), **sauvegarde/restauration horodatée câblées
dans l'éditeur** (`BackupRestoreDialog.kt`), **couleur de dépôt réglable**
(`ColorPickerDialog.kt`, palette fixe), **renommer un dépôt**, **réglage "tri des notes"
appliqué** (était mort, jamais lu par `FileRepositoryAccess.listChildren`), **date de
dernière modification affichée** dans le navigateur, **taille de police/marges/interligne
de l'éditeur réglables** (saisie numérique directe + boutons +/-), **ordre des sections
de `SettingsScreen` réaligné sur Android** (Thème → Éditeur → Langue → Fichiers →
Zettelkasten).

Gaps comblés au round 3 (retirés de cette liste, gardés en note pour l'historique) :
**détection de modification externe** (`ExternalChangeDetector`, dialogue Écraser/
Recharger/Annuler, câblé dans `EditorScreen` — vérifie avant sauvegarde ET en tâche de
fond), **bascule clair/sombre au niveau application** (`ZetteliumTheme.kt`, réglage
Système/Clair/Sombre dans `SettingsScreen`, remplace le `MaterialTheme { ... }` toujours
clair de `Main.kt`), **favoris** (`NoteFavoritesStore`, persistés dans
`AppConfigState.favorites` — pas de magasin séparé, contrairement à Android, voir la doc
du fichier — indicateur étoile + bascule par clic dans `BrowserScreen`).

Gaps déjà comblés au round 2 (retirés de cette liste, gardés en note pour l'historique) :
coloration syntaxique de l'éditeur, aperçu txt2tags rendu, recherche (3 modes + portée
multi-dépôts), navigateur de tags, backlinks, réparation de liens, insertion d'ID/lien,
undo/redo dédié câblé, cases à cocher interactives dans l'aperçu, garde-fou "enregistrer
avant de quitter" (navigation interne ET fermeture de fenêtre), écran Réglages, i18n
FR/EN.

---

## 6. Phasage

Calqué sur zettelium-android/zettelium-web (voir leurs PLAN.md respectifs).

### Phase 1 — Squelette + stockage multi-dépôts + navigateur (fait, cette session)
- Build Gradle (Kotlin JVM + Compose Desktop), wrapper 8.14.3.
- `FileRepositoryAccess`/`AppConfig`/`Indexer` : accès disque, registre de dépôts,
  index en mémoire minimal (titre/zkId/tags/lastModified, pas encore de recherche
  câblée à l'UI).
- `RepositoryPickerScreen` (ajout via `JFileChooser`, suppression, ouverture) +
  `BrowserScreen` (liste plate d'un niveau, navigation sous-dossiers, création de note).

### Phase 2 — Éditeur (fait, cette session, minimal)
- `EditorScreen` : lecture/écriture réelle via `java.io.File`, `TextField` Compose
  standard, suivi `dirty` basique (indicateur `*`, pas de confirmation à la fermeture —
  **gap connu**, à ajouter : garde-fou "enregistrer avant de quitter" comme les 2 autres
  ports).
- Pas de coloration syntaxique, pas d'aperçu — texte brut round-trip uniquement.

### Phase 3 — Parseur txt2tags + aperçu + coloration (fait, round 2)
- `ui/PreviewScreen.kt` : renderer AST → Compose Desktop natif (`LazyColumn`/`Text`/
  `ClickableText`), port de `PreviewScreen.kt` Android réécrit sans dépendance Android
  (images locales via `org.jetbrains.skia.Image`, pas `BitmapFactory`/SAF).
- `ui/SyntaxHighlighting.kt` : `computeSyntaxSpans` (fonction pure, testée en JVM,
  pilotée par `Txt2TagsRegexes` — même banque que le parseur) + `SyntaxHighlightTransformation`
  (`VisualTransformation` à `OffsetMapping.Identity`, câblé sur le `BasicTextField` de
  `EditorScreen`) — mécanisme entièrement différent d'Android (`Editable`/spans mutables)
  mais même résultat visuel, sans le risque de désynchronisation curseur/frappe déjà
  rencontré côté Android (rounds 15/19bis/20).
- Bascule édition/aperçu dans `EditorScreen`, palette de couleurs ([EDITOR_COLOR_SCHEMES])
  et police ([EDITOR_FONTS]) appliquées aux deux modes.

### Phase 4 — Recherche (fait, round 2)
- `ui/SearchScreen.kt` : 3 modes (nom/contenu/#tag), portée dépôt courant/tous les dépôts.
  `Indexer.searchByContent`/`Indexer.tagCounts` ajoutés (scan à la demande, pas de cache
  prématuré, comme prévu).
- `ui/TagBrowserPanel.kt` : liste des tags distincts + comptage, cliquable.

### Phase 5 — Fonctions Zettelkasten (fait, round 2)
- Insertion d'ID (bouton dans `EditorScreen`, utilise `AppConfigState.idGenerationFormat`)
  et de lien (`LinkPickerDialog`, filtrable par nom/ID, dans `EditorScreen.kt`).
- `ui/BacklinksPanel.kt` : liste des notes référençant l'ID de la note ouverte.
- `data/storage/LinkRepair.kt` : port de la version optimisée round 16 Android (un seul
  scan de contenu par note, pas O(notes × zkId)) — `repairAllLinks` (action manuelle,
  icône dans `BrowserScreen`) et `findBacklinks` (lecture seule, `BacklinksPanel`).

### Phase 6 — Réglages/thèmes/i18n (fait, round 2)
- `ui/SettingsScreen.kt` : extensions reconnues, motif/format d'ID (avec aperçu en
  direct), tri des notes, palette de l'éditeur (dont la sentinelle "material"), police,
  langue.
- i18n FR/EN via `java.util.ResourceBundle` (`i18n/Strings.kt` + `src/main/resources/
  i18n/Messages_{fr,en}.properties`) — confirmé comme le mécanisme le plus adapté à
  Compose Desktop, conforme à la suggestion de ce document ; voir CLAUDE.md pour le
  raisonnement. Appliqué à tous les écrans (existants et nouveaux).

### Rounds ultérieurs (faits au round 2, sauf mention contraire)
- Undo/redo dédié (`EditorUndoStack`) : câblé dans `EditorScreen` (boutons + pile par
  note).
- Cases à cocher interactives dans l'aperçu (`Txt2TagsChecklist`) : câblées (tap pour
  basculer, `IdentityHashMap` + double parcours dans le même ordre, comme Android round 32).
- Garde-fou "enregistrer avant de quitter" : câblé à DEUX niveaux — navigation interne
  (`EditorScreen.requestLeave`, généralisé à toute sortie : retour, suivre un lien,
  ouvrir un backlink) et fermeture de fenêtre système (`Main.kt`, `ZetteliumAppState
  .hasUnsavedChanges`/`saveCurrentEditor`).
- **Pas fait** (hors périmètre round 2, voir section 5) : chiffrement de note dans l'UI,
  greffons JS via GraalJS, détection de modification externe, favoris, raccourcis
  d'application, bascule clair/sombre au niveau application.

---

## 7. Audit de fidélité UX/fonctionnelle vs Android (round 4, 2026-08-24)

Comparaison écran par écran avec le VRAI code source de `../zettelium-android` (pas la
mémoire) — méthode imitée de `zettelium-web/CLAUDE.md` round 8 ("gap audit"), 3 agents en
parallèle + vérification directe (grep/lecture) par l'agent principal. Ne liste QUE les
écarts (a) de fonctionnalité/UX/comportement, jamais les différences d'architecture déjà
actées en section 1 (SAF→File, Room→index mémoire, `ModalBottomSheet`→`Dialog`,
`FlingEditText`→`BasicTextField`, Material You dynamique Android-only, greffons JS/
chiffrement déjà notés comme gaps ouverts en section 5).

### Majeur — fonctionnalité entièrement absente côté desktop

- **Aucune opération de fichier sur une note** (renommer/déplacer/dupliquer/supprimer) :
  Android les propose toutes les 4 (menu du clic long dans `BrowserScreen`, `BrowserViewModel
  .renameNote`/`moveNote`/`duplicateNote`/`deleteNote` + confirmation avant suppression) ;
  desktop n'a QUE créer/naviguer/ouvrir. `FileRepositoryAccess.kt` desktop n'a même pas les
  fonctions disque correspondantes.
- **Menu contextuel de sélection de l'éditeur totalement absent** : Android propose Suivre le
  lien / Correcteur / Titre H1-H2-H3 / Gras / Italique / Souligné / Barré / Commentaire /
  Liste / Case à cocher / Indenter / Désindenter / Date / Évaluer. Desktop a **déjà porté et
  testé** `EditorFormatting.kt` (wrapInline/toggleLinePrefix/toggleHeading/indentListLines/
  dedentListLines/continueListOnNewline) mais confirmé par grep : **zéro appel** depuis
  `EditorScreen.kt` — aucune de ces actions n'est accessible depuis l'UI.
- **Évaluation de calcul jamais câblée** : `SExprEval`/`RpnEval`/`InfixEval`/`MathExprEval.kt`
  portés et testés (46 tests) mais confirmé par grep : zéro appel hors de leurs propres
  fichiers. Aucun moyen d'évaluer une sélection dans l'éditeur desktop.
- **Continuation de liste à l'Entrée jamais câblée** : `EditorFormatting.continueListOnNewline`
  porté/testé mais jamais appelé dans `updateContent`/`onValueChange` de `EditorScreen.kt`.
  Taper Entrée dans une liste desktop ne reconduit pas le marqueur (comportement Android
  round 32/34, dont la continuation dédiée pour les cases à cocher).
- **Sauvegarde/restauration horodatée jamais câblée dans l'éditeur** : `FileRepositoryAccess
  .createBackup`/`.listBackupsFor` existent et sont corrects (port fidèle du mécanisme
  Android round 17) mais confirmé par grep : aucun appelant. Aucun bouton "Créer une
  sauvegarde"/"Restaurer une sauvegarde" dans `EditorScreen.kt`.
- **Taille de police/marges/interligne de l'éditeur non paramétrables** : Android
  (`SettingsScreen`, `IntStepperRow`/`FloatStepperRow`, round 10/23) propose taille, marge
  horizontale, marge verticale ET interligne, chacun avec saisie numérique directe. Desktop
  ne propose QUE la famille de police (`ExposedDropdownMenuBox`) — taille figée à
  `MaterialTheme.typography.bodyLarge.fontSize`, aucun réglage de marge/interligne nulle part
  dans le code (confirmé par grep).

### Moyen — fonctionnalité partiellement présente ou mal exposée

- **Couleur d'identification de dépôt non réglable depuis l'UI** : `Repository.colorTag`
  existe dans le modèle, `ZetteliumAppState.setColorTag` existe et persiste correctement,
  mais confirmé par grep : **aucun appelant** — `RepositoryPickerScreen.kt` affiche le
  pastille de couleur en LECTURE SEULE, pas de sélecteur (Android : `ColorPickerDialog`
  interne, palette fixe de 8 couleurs + "aucune").
- **Renommer le dépôt absent** : Android l'a (menu "Options du dépôt", `renameRepository`) ;
  desktop n'a que supprimer/ajouter.
- **Réglage "tri des notes" mort** (`AppConfigState.noteSortOrder`, choix nom/date dans
  `SettingsScreen`) : confirmé par lecture de `FileRepositoryAccess.listChildren` — le tri
  est TOUJOURS dossiers-puis-alphabétique, ce réglage n'est jamais lu. Un réglage qui ne fait
  visiblement rien est un vrai bug, pas juste un gap.
- **Date de dernière modification non affichée** dans le navigateur (Android l'affiche sous
  chaque note depuis le round 8/9) — absent côté desktop malgré `Note.lastModified`/
  `File.lastModified()` déjà disponibles sans coût supplémentaire.
- **Table des matières (TOC) jamais exposée dans l'UI** : `Txt2TagsToc.kt` porté (module pur,
  tests présents) mais aucun panneau/bouton ne l'utilise dans `EditorScreen.kt` — Android a un
  bouton dédié dans la barre d'appli + panneau modal navigable.
- **Pas de création/édition de thème de couleurs personnalisé** : Android
  (`EditorThemesScreen.kt`, `ColorPickerDialog.kt`) permet de dupliquer/modifier/créer une
  palette ; desktop ne propose qu'un choix figé parmi les 8 palettes de `EDITOR_COLOR_SCHEMES`
  + "material".
- **Sauvegarde automatique (autosave) absente** : réglage + minuteur débouncé présents côté
  Android (désactivés par défaut depuis le retour utilisateur round 3 Android, mais
  disponibles) — aucun équivalent, même désactivé par défaut, côté desktop.
- **Ordre des sections de `SettingsScreen` différent d'Android** : Android (round 23) =
  Thème → Éditeur → Langue → Fichiers → Zettelkasten (une seule section "Thème" qui regroupe
  mode clair/sombre ET palette d'éditeur). Desktop = Fichiers → Zettelkasten → Tri → Thème
  application → Thème éditeur → Langue (thème scindé en deux sections, tri ajouté sans
  équivalent Android à cet emplacement).
- **"Aller à l'ID Zettelkasten"** (menu "Plus d'actions" Android, `findBodyIdOccurrence`)
  absent côté desktop.
- **Indicateur de correspondance motif/format d'ID** : Android affiche explicitement si l'ID
  généré correspondrait au motif de détection configuré ; desktop affiche seulement l'ID
  généré, sans cette comparaison.
- **Indicateur de chargement pendant "réparer les liens"** : Android désactive le bouton et
  affiche un spinner pendant l'opération (round 3 Android, retour "semblait ne rien faire") ;
  desktop exécute de façon synchrone sans aucun retour visuel pendant l'opération.

### Mineur — cosmétique / déjà équivalent fonctionnellement

- Icônes différentes sans conséquence fonctionnelle (backlinks `AccountTree` desktop vs
  `Link` Android, etc.).
- Favori : mécanisme différent (icône étoile cliquable directement dans la ligne, desktop)
  vs menu du clic long (Android) — mais la fonctionnalité elle-même (bascule favori) est
  équivalente des deux côtés, juste un point d'entrée différent, cohérent avec l'absence de
  "clic long" comme concept desktop.
- "Garder l'écran allumé" : concept sans objet sur un poste fixe/portable desktop (pas de
  mise en veille d'écran comparable à un mobile en cours de lecture) — pas un gap à combler,
  differerence justifiée par la plateforme.
- Historique de recherche récente : absent des DEUX plateformes, pas un gap desktop.
- Extrait de contexte autour d'un backlink : absent des DEUX plateformes.
- Bouton export/partage dans l'aperçu : absent des DEUX plateformes.

### Comblés ce round (voir CLAUDE.md round 4 pour le détail)

Voir CLAUDE.md pour la liste exacte de ce qui a été implémenté vs reporté avec sa raison.

---

## 8. Références externes consultées

- `../zettelium-android/CLAUDE.md`/`PLAN.md`/`SKILLS.md` — historique complet et
  conventions du portage Android source, pour toute la logique métier portée ici.
- `../zettelium-web/PLAN.md`/`CLAUDE.md` — format/ton attendu de cette documentation,
  et décisions déjà prises en commun (index en mémoire, config `.ini` durable) à ne pas
  redécider.
- Ancien `CLAUDE.md` de ce dossier (étude de faisabilité 2026-08-03, contenu déplacé
  dans le nouveau `CLAUDE.md` section "Statut", round 1) — mesures RSS Chrome vs JVM+
  Compose, piège Gradle système 4.4.1 vs cache wrapper 8.14.3.
