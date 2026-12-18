package io.github.guscoria.metanoiaatril.data

import java.text.Normalizer

/** Texto comparable: sin mayúsculas ni acentos (docs/10, N-6; docs/11, B-2). */
internal fun foldText(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(DIACRITICS, "").lowercase()

private val DIACRITICS = Regex("\\p{Mn}+")

/** Palabras de la búsqueda; vacía si no se busca nada. */
internal fun searchWords(query: String): List<String> = foldText(query).split(' ', '\t', '\n').filter(String::isNotEmpty)
