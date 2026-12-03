package com.yomitanmobile.domain.model

/**
 * Which dictionaries the app SHOWS definitions from — in search results and on
 * the word screen. Independent of what a card is written with
 * (`CARD_MEANING_LANGUAGE`): one may read in English and mine in Japanese, or
 * the other way round.
 *
 * "Monolingual" means the dictionaries on the user's JP-JP list
 * (`CARD_MONOLINGUAL_DICTIONARY`) — the same list the card engine asks, so
 * there is one answer to "which of my dictionaries are 国語辞典".
 */
enum class DefinitionSource(val storageValue: String) {
    BILINGUAL("bilingual"),
    MONOLINGUAL("monolingual");

    companion object {
        /** Bilingual unless the user chose otherwise. */
        fun fromStorage(raw: String?): DefinitionSource =
            entries.firstOrNull { it.storageValue == raw } ?: BILINGUAL
    }
}
