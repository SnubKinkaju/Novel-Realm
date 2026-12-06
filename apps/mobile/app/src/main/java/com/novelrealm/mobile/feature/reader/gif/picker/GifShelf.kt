package com.novelrealm.mobile.feature.reader.gif.picker

/**
 * A chip of the picker: the trending GIFs, the favourites, or a quick search. The quick searches send an English
 * [term], on which the provider finds more than on the French word the chip shows.
 */
enum class GifShelf(val label: String, val term: String = "") {
    TRENDING("Tendances"),
    FAVORITES("Favoris"),
    LOL("Mdr", "lol"),
    SHOCKED("Choqué", "shocked"),
    SAD("Triste", "sad"),
    BRAVO("Bravo", "applause"),
    YES("Oui", "yes"),
    NO("Non", "no"),
}
