package com.novelrealm.module.library.membership;

import org.springframework.http.HttpStatus;

import com.novelrealm.platform.web.SelectionConflictException;

public class ShelfException extends RuntimeException {
    final HttpStatus status;
    final String code;

    private ShelfException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static ShelfException invalid() {
        return new ShelfException(HttpStatus.BAD_REQUEST, "INVALID_SELECTION", "La sélection est invalide.");
    }

    public static ShelfException missing() {
        return new ShelfException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Étagère ou roman introuvable.");
    }

    public static SelectionConflictException choose() {
        return new SelectionConflictException("CATEGORY_SELECTION_REQUIRED", "Choisissez les étagères.");
    }
}
