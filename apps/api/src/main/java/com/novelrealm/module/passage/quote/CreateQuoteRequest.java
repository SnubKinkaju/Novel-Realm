package com.novelrealm.module.passage.quote;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * A quote to keep, given by coordinates and never by its text: the server cuts the text out of the chapter, so that a
 * quote always matches what the chapter says. The offsets count inside the block, start included and end excluded.
 */
record CreateQuoteRequest(
        @NotNull(message = "Le bloc est obligatoire")
        @Min(value = 0, message = "Index de bloc invalide")
        Integer blockIndex,

        @NotNull(message = "Le début de la sélection est obligatoire")
        @Min(value = 0, message = "Début de sélection invalide")
        Integer startOffset,

        @NotNull(message = "La fin de la sélection est obligatoire")
        @Min(value = 1, message = "Fin de sélection invalide")
        Integer endOffset
) {}
