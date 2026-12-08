package com.novelrealm.module.passage.quote;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.jspecify.annotations.Nullable;

/** The server extracts the quote from chapter text. UTF-16 offsets are block-local and the end is exclusive. */
record CreateQuoteRequest(
        @NotNull(message = "Le bloc est obligatoire")
        @Min(value = 0, message = "Index de bloc invalide")
        Integer blockIndex,

        @NotNull(message = "Le début de la sélection est obligatoire")
        @Min(value = 0, message = "Début de sélection invalide")
        Integer startOffset,

        @NotNull(message = "La fin de la sélection est obligatoire")
        @Min(value = 0, message = "Fin de sélection invalide")
        Integer endOffset,

        @Min(value = 0, message = "Index de bloc invalide")
        @Nullable Integer endBlockIndex
) {}
