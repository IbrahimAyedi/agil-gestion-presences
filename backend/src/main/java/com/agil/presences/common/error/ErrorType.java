package com.agil.presences.common.error;

/**
 * Catégorie d'erreur métier, indépendante de HTTP. La correspondance avec les codes attendus par le frontend
 * (frontend/src/lib/api.ts) sera faite par le gestionnaire d'exceptions de la couche web.
 */
public enum ErrorType {
    VALIDATION(400),
    FORBIDDEN(403),
    NOT_FOUND(404),
    CONFLICT(409);

    private final int httpStatus;

    ErrorType(int httpStatus) {
        this.httpStatus = httpStatus;
    }

    public int httpStatus() {
        return httpStatus;
    }
}
