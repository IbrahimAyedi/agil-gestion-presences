package com.agil.presences.common.web;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

/**
 * Corps d'erreur attendu par le frontend (frontend/src/lib/api.ts) :
 * {@code { "message": "...", "fields": { "champ": "message" } }}.
 * {@code fields} est omis lorsqu'il est vide.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(String message, Map<String, String> fields) {

    public static ApiError of(String message) {
        return new ApiError(message, Map.of());
    }
}
