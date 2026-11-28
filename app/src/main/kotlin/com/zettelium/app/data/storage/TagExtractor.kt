package com.zettelium.app.data.storage

import com.zettelium.app.parser.Txt2TagsRegexes

/**
 * Extraction des `#tag` inline pour l'indexation (PLAN.md section 2, "Tags"). Pas une
 * syntaxe txt2tags — convention propre à Zettelium, appliquée sur le texte brut, pas sur
 * l'AST du parseur.
 *
 * Regex PARTAGÉE avec `Txt2TagsRegexes.hashTag` (même définition utilisée par le rendu
 * cliquable en aperçu, `parser/Txt2TagsInline.kt`/`ui/PreviewScreen.kt` — gap Android round
 * 45 comblé ici) : jamais afficher un tag cliquable qui listerait des résultats différents
 * de ce qui est indexé.
 */
object TagExtractor {
    fun extract(content: String): Set<String> =
        Txt2TagsRegexes.hashTag.findAll(content).map { it.groupValues[1] }.toSet()
}
