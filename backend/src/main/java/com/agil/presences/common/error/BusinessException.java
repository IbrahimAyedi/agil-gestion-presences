package com.agil.presences.common.error;

import java.util.Map;

/**
 * Refus métier attendu (règle, droit, état, référence). Porte le message affiché par le frontend et,
 * si utile, les erreurs par champ. Provoque l'annulation de la transaction en cours.
 */
public class BusinessException extends RuntimeException {

    private final ErrorType type;
    private final Map<String, String> fields;

    public BusinessException(ErrorType type, String message, Map<String, String> fields) {
        super(message);
        this.type = type;
        this.fields = Map.copyOf(fields);
    }

    public static BusinessException validation(String message, Map<String, String> fields) {
        return new BusinessException(ErrorType.VALIDATION, message, fields);
    }

    public static BusinessException validation(String message) {
        return validation(message, Map.of());
    }

    public static BusinessException forbidden(String message) {
        return new BusinessException(ErrorType.FORBIDDEN, message, Map.of());
    }

    public static BusinessException notFound(String message) {
        return new BusinessException(ErrorType.NOT_FOUND, message, Map.of());
    }

    public static BusinessException conflict(String message) {
        return conflict(message, Map.of());
    }

    public static BusinessException conflict(String message, Map<String, String> fields) {
        return new BusinessException(ErrorType.CONFLICT, message, fields);
    }

    public ErrorType type() {
        return type;
    }

    public Map<String, String> fields() {
        return fields;
    }
}
