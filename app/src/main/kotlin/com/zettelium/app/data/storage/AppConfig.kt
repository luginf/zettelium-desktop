package com.zettelium.app.data.storage

import com.zettelium.app.data.Repository
import com.zettelium.app.ui.EditorColorScheme
import java.io.File

/**
 * Réglages globaux + registre des dépôts enregistrés, persistés localement via
 * [IniConfigStore] (même format `.ini` que les 3 autres ports). Écrit dans le dossier de
 * config standard de l'utilisateur (`~/.config/zettelium/config.ini` sous Linux) — PAS un
 * dépôt utilisateur, donc `java.io.File` direct est explicitement acceptable ici (PLAN.md
 * décision 4, cohérent avec "Ne jamais faire" côté Android qui autorise déjà `filesDir`
 * pour ce même genre de config interne).
 *
 * Distinct de l'export "durable" dans le dépôt primaire (`zettelium.ini`, voir
 * [DurableConfigStore]) : ce fichier-ci doit exister et être lisible **avant même** qu'un
 * dépôt soit ouvert (il contient la liste des dépôts eux-mêmes) — l'export durable, lui,
 * ne peut être écrit qu'une fois qu'un premier dépôt existe.
 */
data class AppConfigState(
    val repositories: List<Repository> = emptyList(),
    val noteExtensions: List<String> = listOf("txt", "t2t", "md"),
    val allExtensions: Boolean = false,
    val idPattern: String = "id\\d{8}x\\d{6}|\\d{14}",
    val idGenerationFormat: String = "id%Y%M%Dx%h%m%s",
    val noteSortOrder: String = "name",
    /** Favoris en tête de la liste des notes, quel que soit [noteSortOrder]. */
    val noteSortFavoritesFirst: Boolean = false,
    /** Clé de [com.zettelium.app.ui.EDITOR_COLOR_SCHEMES], ou `"material"` (sentinelle :
     *  pas de palette fixe, suit les couleurs Material3 de l'appli) — Phase 6. */
    val editorColorScheme: String = "material",
    /** Thèmes de couleurs d'éditeur créés par l'utilisateur — round "inventaire d'UI
     *  comparable", demande explicite de l'utilisateur : port d'`AppSettings
     *  .customEditorSchemes` Android (`EditorThemesScreen.kt`). */
    val customEditorSchemes: Map<String, EditorColorScheme> = emptyMap(),
    /** Libellé de [com.zettelium.app.ui.EDITOR_FONTS] (`EditorFont.label`) — Phase 6. */
    val editorFont: String = "Monospace",
    /** Taille de police de l'éditeur, en sp — gap comblé round 4 (audit de fidélité : Android
     *  propose taille/marges/interligne avec saisie numérique directe, desktop n'avait que la
     *  famille de police). Défaut identique à l'ancien codage en dur
     *  (`MaterialTheme.typography.bodyLarge.fontSize`, 16sp). */
    val editorFontSize: Float = 16f,
    /** Marge horizontale de l'éditeur, en dp — défaut identique à l'ancien `padding(8.dp)`. */
    val editorMarginHorizontal: Float = 8f,
    /** Marge verticale de l'éditeur, en dp. */
    val editorMarginVertical: Float = 8f,
    /** Multiplicateur d'interligne de l'éditeur (1.0 = hauteur de ligne par défaut de la police). */
    val editorLineSpacing: Float = 1.0f,
    /** `"system"`/`"fr"`/`"en"` — voir `com.zettelium.app.i18n.Strings.setLanguage`. */
    val appLanguage: String = "system",
    /** `"system"`/`"light"`/`"dark"` — voir `com.zettelium.app.ui.resolveDarkTheme`. Gap
     *  comblé round 3 (PLAN.md section 5, "Bascule clair/sombre au niveau application"). */
    val themeMode: String = "system",
    /** Notes marquées favorites — clés `"repositoryId\tpath"`, voir `NoteFavoritesStore`.
     *  Gap comblé round 3 (PLAN.md section 5, "Favoris"). */
    val favorites: Set<String> = emptySet(),
    /** Mode aperçu de l'éditeur — réglage GLOBAL, pas par note (gap Android round 44 comblé :
     *  retour utilisateur Android "le mode prévisualisation devrait rester fixe même lorsqu'on
     *  change de page ou de note, il faut la décocher explicitement"). Avant ce round, c'était
     *  un `remember(screen.relativePath)` local à `EditorScreen`, réinitialisé à chaque note. */
    val previewModeEnabled: Boolean = false,
    /** Table des matières épinglée en panneau à droite de la note (comme writhdeck). */
    val tocPinned: Boolean = false,
    /** Dépôt dont `plugins/` est proposé en plus de celui du dépôt courant (menu "Greffons",
     *  `EditorScreen`) — évite de dupliquer un greffon dans chaque dépôt. `null` = aucun. */
    val globalPluginsRepositoryId: String? = null,
    /** Noms de fichier des greffons désactivés (restent installés, masqués du menu). */
    val disabledPlugins: Set<String> = emptySet(),
    /** Ordre choisi des greffons (noms de fichier) ; les absents viennent après, par nom. */
    val pluginOrder: List<String> = emptyList(),
    /** Puce de couleur par greffon : nom de fichier -> hex. */
    val pluginColors: Map<String, String> = emptyMap(),
    /** Dernière note ouverte (rouverte au lancement), avec sa ligne (0 = début). */
    val lastOpenedRepositoryId: String? = null,
    val lastOpenedPath: String? = null,
    val lastOpenedLine: Int = 0,
    /** Au lancement : `"last_note"`, `"last_repo"` ou `"home"`. */
    val startupMode: String = "last_note",
    /** Onglets de notes ; désactivés, une seule note est retenue. */
    val tabsEnabled: Boolean = true,
    // Images jointes (voir `Attachments`) : mêmes clés que les autres ports.
    val listImages: Boolean = false,
    val imageLocation: String = "note",
    val imageNaming: String = "original",
    val imageMaxKb: Int = 0,
    /** Teinte des notes selon l'ancienneté (voir `NoteAge`) : interrupteur et seuils en jours. */
    val ageTint: Boolean = true,
    val ageDay1: Int = 7,
    val ageDay2: Int = 30,
    val ageDay3: Int = 180,
    /** Image affichée sous sa ligne dans l'éditeur (hors aperçu). */
    val editorImagePreview: Boolean = false,
    /** Coloration syntaxique de l'éditeur (désactivable : gros fichiers). */
    val syntaxHighlighting: Boolean = true,
    /** Éditeur Swing pour les très gros textes (le champ Compose remet tout le texte en page à chaque frappe). */
    val largeNoteEditor: Boolean = true,
    /** Enregistrement automatique des notes modifiées, toutes les [autoSaveMinutes] minutes. */
    val autoSave: Boolean = false,
    val autoSaveMinutes: Int = 5,
    /** Rendu logiciel de Skia (contourne les plantages de pilotes GPU) ; lu au démarrage. */
    val softwareRendering: Boolean = false,
    /** Grossissement de toute l'interface (écrans haute définition), propre à ce poste (non exporté). */
    val uiScale: Float = 1f,
    /** Barre d'outils de mise en forme au-dessus de l'éditeur. */
    val editorToolbar: Boolean = false,
    /** Multiplicateur des marges en mode sans distraction (1 à 5). */
    val distractionMarginFactor: Int = 1,
    /** Balisage du menu contextuel et de l'aperçu : `"txt2tags"` ou `"markdown"`. */
    val markupPreference: String = "txt2tags",
    /** Table du balisage `custom`, voir `CustomSyntaxConfig.encode`. */
    val customSyntax: String = com.zettelium.app.parser.CustomSyntaxConfig().encode(),
    /** Dernier dépôt affiché (navigateur ou note). */
    val lastRepositoryId: String? = null,
    /** Onglets de notes ouverts, un par entrée `idDépôt\tchemin` (l'actif = la note ouverte à l'écran). */
    val openTabs: List<String> = emptyList(),
    /** Recherche (nom/contenu/tag) sensible à la casse ET aux accents si `true` — par défaut
     *  `false` (insensible : "depart" trouve "départ"), voir `Indexer.foldForSearch`. */
    val searchAccentSensitive: Boolean = false,
    /** Raccourcis clavier modifiés (id d'action -> touche), voir `ui/Shortcuts`. */
    val shortcuts: Map<String, String> = emptyMap(),
    /** Police de l'aperçu : `""` = défaut (système), un libellé de `EDITOR_FONTS`, ou
     *  `"custom:<fichier>"` (voir `CustomFonts`) — port des réglages d'aperçu Android. */
    val previewFont: String = "",
    val previewFontSize: Float = 14f,
    val previewHeadingScale: Float = 1.0f,
    /** 1.0 = interligne natif. */
    val previewLineSpacing: Float = 1.0f,
    val previewMarginHorizontal: Float = 16f,
    /** Retrait gauche ajouté aux blocs hors titres. */
    val previewTextIndent: Float = 0f,
    /** Espace sous un titre, avant le texte qui suit. */
    val previewHeadingSpacing: Float = 8f,
    /** Titre de la note liée devant un lien Zettelkasten. */
    val previewLinkTitles: Boolean = true,
)

object AppConfig {
    private const val KEY_REPOSITORIES = "repositories"
    private const val KEY_EXTENSIONS = "note_extensions"
    private const val KEY_ALL_EXTENSIONS = "all_extensions"
    private const val KEY_ID_PATTERN = "id_pattern"
    private const val KEY_ID_FORMAT = "id_generation_format"
    private const val KEY_SORT_ORDER = "note_sort_order"
    private const val KEY_SORT_FAVORITES_FIRST = "note_sort_favorites_first"
    private const val KEY_EDITOR_COLOR_SCHEME = "editor_color_scheme"
    private const val KEY_CUSTOM_EDITOR_SCHEMES = "custom_editor_schemes"
    private const val KEY_EDITOR_FONT = "editor_font"
    private const val KEY_EDITOR_FONT_SIZE = "editor_font_size"
    private const val KEY_EDITOR_MARGIN_H = "editor_margin_horizontal"
    private const val KEY_EDITOR_MARGIN_V = "editor_margin_vertical"
    private const val KEY_EDITOR_LINE_SPACING = "editor_line_spacing"
    private const val KEY_APP_LANGUAGE = "app_language"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_FAVORITES = "favorites"
    private const val KEY_PREVIEW_MODE = "preview_mode_enabled"
    private const val KEY_TOC_PINNED = "toc_pinned"
    private const val KEY_GLOBAL_PLUGINS_REPO_ID = "global_plugins_repository_id"
    private const val KEY_LAST_OPENED_REPO = "last_opened_repository_id"
    private const val KEY_LAST_OPENED_PATH = "last_opened_path"
    private const val KEY_LAST_OPENED_LINE = "last_opened_line"
    private const val KEY_OPEN_TABS = "open_tabs"
    private const val KEY_STARTUP_MODE = "startup_mode"
    private const val KEY_TABS_ENABLED = "tabs_enabled"
    private const val KEY_MARKUP = "markup_preference"
    private const val KEY_CUSTOM_SYNTAX = "custom_syntax"
    private const val KEY_LAST_REPO = "last_repository_id"
    private const val KEY_DISABLED_PLUGINS = "disabled_plugins"
    private const val KEY_PLUGIN_ORDER = "plugin_order"
    private const val KEY_PLUGIN_COLORS = "plugin_colors"
    private const val KEY_SEARCH_ACCENT_SENSITIVE = "search_accent_sensitive"
    private const val KEY_SHORTCUTS = "shortcuts"
    private const val KEY_PREVIEW_FONT = "preview_font_family"
    private const val KEY_PREVIEW_FONT_SIZE = "preview_font_size_sp"
    private const val KEY_PREVIEW_HEADING_SCALE = "preview_heading_scale"
    private const val KEY_PREVIEW_LINE_SPACING = "preview_line_spacing"
    private const val KEY_PREVIEW_MARGIN_H = "preview_margin_horizontal_dp"
    private const val KEY_PREVIEW_TEXT_INDENT = "preview_text_indent_dp"
    private const val KEY_PREVIEW_HEADING_SPACING = "preview_heading_spacing_dp"
    private const val KEY_PREVIEW_LINK_TITLES = "preview_link_titles"

    fun configDir(): File {
        val appData = System.getenv("APPDATA")
        if (System.getProperty("os.name").startsWith("Windows") && !appData.isNullOrBlank()) return File(appData, "Zettelium")
        val xdgConfig = System.getenv("XDG_CONFIG_HOME")
        val base = if (!xdgConfig.isNullOrBlank()) File(xdgConfig) else File(System.getProperty("user.home"), ".config")
        return File(base, "zettelium")
    }

    fun configFile(dir: File = configDir()): File = File(dir, "config.ini")

    /** [dir] injectable pour les tests (semantics/UI notamment, [ZetteliumAppState]) — ne
     *  jamais lire/écrire le vrai `~/.config/zettelium` d'un utilisateur pendant un test.
     *  Par défaut, comportement de production inchangé. */
    fun load(dir: File = configDir()): AppConfigState {
        val file = configFile(dir)
        if (!file.exists()) return AppConfigState()
        val map = IniConfigStore.parse(file.readText(Charsets.UTF_8))
        return AppConfigState(
            repositories = decodeRepositories(map[KEY_REPOSITORIES].orEmpty()),
            noteExtensions = map[KEY_EXTENSIONS]?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
                ?: AppConfigState().noteExtensions,
            allExtensions = IniConfigStore.bool(map[KEY_ALL_EXTENSIONS]) ?: false,
            idPattern = if (hasOldIdDefaults(map)) AppConfigState().idPattern
                else map[KEY_ID_PATTERN]?.ifBlank { null } ?: AppConfigState().idPattern,
            idGenerationFormat = if (hasOldIdDefaults(map)) AppConfigState().idGenerationFormat
                else map[KEY_ID_FORMAT]?.ifBlank { null } ?: AppConfigState().idGenerationFormat,
            startupMode = map[KEY_STARTUP_MODE]?.ifBlank { null } ?: "last_note",
            tabsEnabled = IniConfigStore.bool(map[KEY_TABS_ENABLED]) ?: true,
            listImages = IniConfigStore.bool(map["list_images"]) ?: false,
            imageLocation = map["image_location"]?.ifBlank { null } ?: "note",
            imageNaming = map["image_naming"]?.ifBlank { null } ?: "original",
            imageMaxKb = map["image_max_kb"]?.toIntOrNull() ?: 0,
            ageTint = IniConfigStore.bool(map["age_tint"]) ?: true,
            ageDay1 = map["age_day1"]?.toIntOrNull()?.coerceAtLeast(0) ?: 7,
            ageDay2 = map["age_day2"]?.toIntOrNull()?.coerceAtLeast(0) ?: 30,
            ageDay3 = map["age_day3"]?.toIntOrNull()?.coerceAtLeast(0) ?: 180,
            editorImagePreview = IniConfigStore.bool(map["editor_image_preview"]) ?: false,
            syntaxHighlighting = IniConfigStore.bool(map["syntax_highlighting"]) ?: true,
            largeNoteEditor = IniConfigStore.bool(map["large_note_editor"]) ?: true,
            autoSave = IniConfigStore.bool(map["auto_save"]) ?: false,
            autoSaveMinutes = (map["auto_save_minutes"]?.toIntOrNull() ?: 5).coerceIn(1, 60),
            uiScale = com.zettelium.app.ui.normalizeUiScale(map["ui_scale"]?.toFloatOrNull() ?: 1f),
            softwareRendering = IniConfigStore.bool(map["software_rendering"]) ?: false,
            editorToolbar = IniConfigStore.bool(map["editor_toolbar"]) ?: false,
            distractionMarginFactor = map["distraction_margin_factor"]?.toIntOrNull()?.coerceIn(1, 5) ?: 1,
            markupPreference = map[KEY_MARKUP]?.ifBlank { null } ?: "txt2tags",
            customSyntax = map[KEY_CUSTOM_SYNTAX]?.ifBlank { null } ?: com.zettelium.app.parser.CustomSyntaxConfig().encode(),
            lastRepositoryId = map[KEY_LAST_REPO]?.ifBlank { null },
            noteSortOrder = map[KEY_SORT_ORDER]?.ifBlank { null } ?: "name",
            noteSortFavoritesFirst = IniConfigStore.bool(map[KEY_SORT_FAVORITES_FIRST]) ?: false,
            editorColorScheme = map[KEY_EDITOR_COLOR_SCHEME]?.ifBlank { null } ?: AppConfigState().editorColorScheme,
            customEditorSchemes = decodeCustomEditorSchemes(map[KEY_CUSTOM_EDITOR_SCHEMES].orEmpty()),
            editorFont = map[KEY_EDITOR_FONT]?.ifBlank { null } ?: AppConfigState().editorFont,
            editorFontSize = map[KEY_EDITOR_FONT_SIZE]?.toFloatOrNull() ?: AppConfigState().editorFontSize,
            editorMarginHorizontal = map[KEY_EDITOR_MARGIN_H]?.toFloatOrNull() ?: AppConfigState().editorMarginHorizontal,
            editorMarginVertical = map[KEY_EDITOR_MARGIN_V]?.toFloatOrNull() ?: AppConfigState().editorMarginVertical,
            editorLineSpacing = map[KEY_EDITOR_LINE_SPACING]?.toFloatOrNull() ?: AppConfigState().editorLineSpacing,
            appLanguage = map[KEY_APP_LANGUAGE]?.ifBlank { null } ?: AppConfigState().appLanguage,
            themeMode = map[KEY_THEME_MODE]?.ifBlank { null } ?: AppConfigState().themeMode,
            favorites = map[KEY_FAVORITES]?.split("\n")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            previewModeEnabled = IniConfigStore.bool(map[KEY_PREVIEW_MODE]) ?: false,
            tocPinned = IniConfigStore.bool(map[KEY_TOC_PINNED]) ?: false,
            globalPluginsRepositoryId = map[KEY_GLOBAL_PLUGINS_REPO_ID]?.ifBlank { null },
            disabledPlugins = map[KEY_DISABLED_PLUGINS]?.split("\n")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            pluginOrder = map[KEY_PLUGIN_ORDER]?.split("\n")?.filter { it.isNotBlank() } ?: emptyList(),
            pluginColors = map[KEY_PLUGIN_COLORS]?.split("\n")?.mapNotNull { l -> l.split("\t").takeIf { it.size == 2 }?.let { it[0] to it[1] } }?.toMap() ?: emptyMap(),
            lastOpenedRepositoryId = map[KEY_LAST_OPENED_REPO]?.ifBlank { null },
            lastOpenedPath = map[KEY_LAST_OPENED_PATH]?.ifBlank { null },
            lastOpenedLine = map[KEY_LAST_OPENED_LINE]?.toIntOrNull() ?: 0,
            openTabs = map[KEY_OPEN_TABS]?.split("\n")?.filter { it.isNotBlank() } ?: emptyList(),
            searchAccentSensitive = IniConfigStore.bool(map[KEY_SEARCH_ACCENT_SENSITIVE]) ?: false,
            shortcuts = map[KEY_SHORTCUTS]?.split("\n")?.filter { it.isNotBlank() }?.associate { it.substringBefore('\t') to it.substringAfter('\t', "") } ?: emptyMap(),
            previewFont = map[KEY_PREVIEW_FONT].orEmpty(),
            previewFontSize = map[KEY_PREVIEW_FONT_SIZE]?.toFloatOrNull() ?: AppConfigState().previewFontSize,
            previewHeadingScale = map[KEY_PREVIEW_HEADING_SCALE]?.toFloatOrNull() ?: AppConfigState().previewHeadingScale,
            previewLineSpacing = map[KEY_PREVIEW_LINE_SPACING]?.toFloatOrNull() ?: AppConfigState().previewLineSpacing,
            previewMarginHorizontal = map[KEY_PREVIEW_MARGIN_H]?.toFloatOrNull() ?: AppConfigState().previewMarginHorizontal,
            previewTextIndent = map[KEY_PREVIEW_TEXT_INDENT]?.toFloatOrNull() ?: AppConfigState().previewTextIndent,
            previewHeadingSpacing = map[KEY_PREVIEW_HEADING_SPACING]?.toFloatOrNull() ?: AppConfigState().previewHeadingSpacing,
            previewLinkTitles = IniConfigStore.bool(map[KEY_PREVIEW_LINK_TITLES]) ?: true,
        )
    }

    /** Anciennes valeurs par défaut jamais modifiées : remplacées par les nouvelles. */
    private fun hasOldIdDefaults(map: Map<String, String>) =
        map[KEY_ID_PATTERN] == "\\d{14}" && (map[KEY_ID_FORMAT] ?: "%Y%M%D%h%m%s") == "%Y%M%D%h%m%s"

    fun save(state: AppConfigState, dir: File = configDir()) {
        dir.mkdirs()
        val map = linkedMapOf(
            KEY_REPOSITORIES to encodeRepositories(state.repositories),
            KEY_EXTENSIONS to state.noteExtensions.joinToString(","),
            KEY_ALL_EXTENSIONS to IniConfigStore.yesNo(state.allExtensions),
            KEY_ID_PATTERN to state.idPattern,
            KEY_ID_FORMAT to state.idGenerationFormat,
            KEY_SORT_ORDER to state.noteSortOrder,
            KEY_SORT_FAVORITES_FIRST to IniConfigStore.yesNo(state.noteSortFavoritesFirst),
            KEY_EDITOR_COLOR_SCHEME to state.editorColorScheme,
            KEY_CUSTOM_EDITOR_SCHEMES to encodeCustomEditorSchemes(state.customEditorSchemes),
            KEY_EDITOR_FONT to state.editorFont,
            KEY_EDITOR_FONT_SIZE to state.editorFontSize.toString(),
            KEY_EDITOR_MARGIN_H to state.editorMarginHorizontal.toString(),
            KEY_EDITOR_MARGIN_V to state.editorMarginVertical.toString(),
            KEY_EDITOR_LINE_SPACING to state.editorLineSpacing.toString(),
            KEY_APP_LANGUAGE to state.appLanguage,
            KEY_THEME_MODE to state.themeMode,
            KEY_FAVORITES to state.favorites.joinToString("\n"),
            KEY_PREVIEW_MODE to IniConfigStore.yesNo(state.previewModeEnabled),
            KEY_TOC_PINNED to IniConfigStore.yesNo(state.tocPinned),
            KEY_GLOBAL_PLUGINS_REPO_ID to state.globalPluginsRepositoryId.orEmpty(),
            KEY_DISABLED_PLUGINS to state.disabledPlugins.joinToString("\n"),
            KEY_PLUGIN_ORDER to state.pluginOrder.joinToString("\n"),
            KEY_PLUGIN_COLORS to state.pluginColors.entries.joinToString("\n") { it.key + "\t" + it.value },
            KEY_LAST_OPENED_REPO to state.lastOpenedRepositoryId.orEmpty(),
            KEY_LAST_OPENED_PATH to state.lastOpenedPath.orEmpty(),
            KEY_LAST_OPENED_LINE to state.lastOpenedLine.toString(),
            KEY_OPEN_TABS to state.openTabs.joinToString("\n"),
            KEY_STARTUP_MODE to state.startupMode,
            KEY_TABS_ENABLED to IniConfigStore.yesNo(state.tabsEnabled),
            "list_images" to IniConfigStore.yesNo(state.listImages),
            "image_location" to state.imageLocation,
            "image_naming" to state.imageNaming,
            "image_max_kb" to state.imageMaxKb.toString(),
            "age_tint" to IniConfigStore.yesNo(state.ageTint),
            "age_day1" to state.ageDay1.toString(),
            "age_day2" to state.ageDay2.toString(),
            "age_day3" to state.ageDay3.toString(),
            "editor_image_preview" to IniConfigStore.yesNo(state.editorImagePreview),
            "syntax_highlighting" to IniConfigStore.yesNo(state.syntaxHighlighting),
            "large_note_editor" to IniConfigStore.yesNo(state.largeNoteEditor),
            "auto_save" to IniConfigStore.yesNo(state.autoSave),
            "auto_save_minutes" to state.autoSaveMinutes.toString(),
            "ui_scale" to state.uiScale.toString(),
            "software_rendering" to IniConfigStore.yesNo(state.softwareRendering),
            "editor_toolbar" to IniConfigStore.yesNo(state.editorToolbar),
            "distraction_margin_factor" to state.distractionMarginFactor.toString(),
            KEY_MARKUP to state.markupPreference,
            KEY_CUSTOM_SYNTAX to state.customSyntax,
            KEY_LAST_REPO to state.lastRepositoryId.orEmpty(),
            KEY_SEARCH_ACCENT_SENSITIVE to IniConfigStore.yesNo(state.searchAccentSensitive),
            KEY_SHORTCUTS to state.shortcuts.entries.joinToString("\n") { it.key + "\t" + it.value },
            KEY_PREVIEW_FONT to state.previewFont,
            KEY_PREVIEW_FONT_SIZE to state.previewFontSize.toString(),
            KEY_PREVIEW_HEADING_SCALE to state.previewHeadingScale.toString(),
            KEY_PREVIEW_LINE_SPACING to state.previewLineSpacing.toString(),
            KEY_PREVIEW_MARGIN_H to state.previewMarginHorizontal.toString(),
            KEY_PREVIEW_TEXT_INDENT to state.previewTextIndent.toString(),
            KEY_PREVIEW_HEADING_SPACING to state.previewHeadingSpacing.toString(),
            KEY_PREVIEW_LINK_TITLES to IniConfigStore.yesNo(state.previewLinkTitles),
        )
        configFile(dir).writeText(IniConfigStore.write(map), Charsets.UTF_8)
    }

    /**
     * Un dépôt par ligne, champs séparés par une tabulation (jamais présente dans un chemin
     * de dossier ni un nom) — `IniConfigStore.write`/`.parse` échappent déjà `\n` dans la
     * valeur globale, donc ces lignes internes survivent intactes au round-trip `.ini`.
     */
    private fun encodeRepositories(repos: List<Repository>): String =
        repos.joinToString("\n") { r ->
            listOf(
                r.id,
                r.rootPath,
                r.displayName,
                r.order.toString(),
                r.colorTag.orEmpty(),
                r.includeExtensionInLinks.toString(),
            ).joinToString("\t")
        }

    /** Un thème par ligne, mêmes précautions que [encodeRepositories] (tabulation comme
     *  séparateur de champs, jamais présente dans un code hexa `#RRGGBB`). */
    private fun encodeCustomEditorSchemes(schemes: Map<String, EditorColorScheme>): String =
        schemes.entries.joinToString("\n") { (name, s) ->
            listOf(
                name, s.background, s.text, s.selection, s.heading, s.comment, s.markup,
                s.backgroundAlt, s.textAlt, s.selectionAlt, s.headingAlt, s.commentAlt, s.markupAlt,
            ).joinToString("\t")
        }

    private fun decodeCustomEditorSchemes(blob: String): Map<String, EditorColorScheme> {
        if (blob.isBlank()) return emptyMap()
        return blob.split("\n").filter { it.isNotBlank() }.mapNotNull { line ->
            val p = line.split("\t")
            if (p.size < 13) return@mapNotNull null
            p[0] to EditorColorScheme(
                background = p[1], text = p[2], selection = p[3], heading = p[4], comment = p[5], markup = p[6],
                backgroundAlt = p[7], textAlt = p[8], selectionAlt = p[9], headingAlt = p[10], commentAlt = p[11], markupAlt = p[12],
            )
        }.toMap()
    }

    private fun decodeRepositories(blob: String): List<Repository> {
        if (blob.isBlank()) return emptyList()
        return blob.split("\n").filter { it.isNotBlank() }.mapNotNull { line ->
            val parts = line.split("\t")
            if (parts.size < 3) return@mapNotNull null
            Repository(
                id = parts[0],
                rootPath = parts[1],
                displayName = parts[2],
                order = parts.getOrNull(3)?.toIntOrNull() ?: 0,
                colorTag = parts.getOrNull(4)?.ifBlank { null },
                includeExtensionInLinks = parts.getOrNull(5)?.toBoolean() ?: false,
            )
        }
    }
}

/**
 * Export "durable" des réglages dans le dépôt **primaire** (le premier dépôt par ordre
 * d'affichage) — même convention `.ini` que les 2 autres ports (`zettelium.ini`), pour
 * qu'une réinstallation retrouve ses réglages en ré-ajoutant simplement ce dossier. Écrit
 * en best-effort (silencieux si le dépôt primaire n'est pas accessible) — jamais la seule
 * copie de vérité, [AppConfig] locale reste la source utilisée au démarrage.
 *
 * N'exporte PAS [AppConfigState.favorites] : chaque clé est préfixée d'un `repositoryId` UUID
 * généré localement à l'ajout du dépôt (voir `Repository.kt`) — un `zettelium.ini` restauré
 * sur un autre poste (ou après un ré-ajout du même dossier ici) obtiendrait un nouveau
 * `repositoryId`, rendant ces clés orphelines. Même limite déjà acceptée pour la liste des
 * dépôts elle-même (non exportée non plus, "ce serait un chemin d'un autre poste").
 */
object DurableConfigStore {
    private const val FILE_NAME = "zettelium.ini"

    fun write(primaryRepoRoot: File, state: AppConfigState) {
        runCatching {
            val map = linkedMapOf(
                "note_extensions" to state.noteExtensions.joinToString(","),
                "all_extensions" to IniConfigStore.yesNo(state.allExtensions),
                "id_pattern" to state.idPattern,
                "id_generation_format" to state.idGenerationFormat,
                "note_sort_order" to state.noteSortOrder,
                "note_sort_favorites_first" to IniConfigStore.yesNo(state.noteSortFavoritesFirst),
                "editor_color_scheme" to state.editorColorScheme,
                "editor_font" to state.editorFont,
                "editor_font_size" to state.editorFontSize.toString(),
                "editor_margin_horizontal" to state.editorMarginHorizontal.toString(),
                "editor_margin_vertical" to state.editorMarginVertical.toString(),
                "editor_line_spacing" to state.editorLineSpacing.toString(),
                "theme_mode" to state.themeMode,
                "app_language" to state.appLanguage,
                "search_accent_sensitive" to IniConfigStore.yesNo(state.searchAccentSensitive),
                "preview_font_family" to state.previewFont,
                "preview_font_size_sp" to state.previewFontSize.toString(),
                "preview_heading_scale" to state.previewHeadingScale.toString(),
                "preview_line_spacing" to state.previewLineSpacing.toString(),
                "preview_margin_horizontal_dp" to state.previewMarginHorizontal.toString(),
                "preview_text_indent_dp" to state.previewTextIndent.toString(),
                "preview_heading_spacing_dp" to state.previewHeadingSpacing.toString(),
                "preview_link_titles" to IniConfigStore.yesNo(state.previewLinkTitles),
                "tabs_enabled" to IniConfigStore.yesNo(state.tabsEnabled),
                "list_images" to IniConfigStore.yesNo(state.listImages),
                "image_location" to state.imageLocation,
                "image_naming" to state.imageNaming,
                "image_max_kb" to state.imageMaxKb.toString(),
            "age_tint" to IniConfigStore.yesNo(state.ageTint),
            "age_day1" to state.ageDay1.toString(),
            "age_day2" to state.ageDay2.toString(),
            "age_day3" to state.ageDay3.toString(),
                "editor_image_preview" to IniConfigStore.yesNo(state.editorImagePreview),
            )
            File(primaryRepoRoot, FILE_NAME).writeText(IniConfigStore.write(map), Charsets.UTF_8)
        }
    }
}

fun AppConfigState.ageTintSettings() = com.zettelium.app.ui.AgeTintSettings(ageTint, ageDay1, ageDay2, ageDay3)
