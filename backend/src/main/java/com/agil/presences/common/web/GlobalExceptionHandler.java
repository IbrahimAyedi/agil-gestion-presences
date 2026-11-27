package com.agil.presences.common.web;

import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Gestionnaire global des exceptions REST.
 * Garantit le format contractuel {@link ApiError} ({@code message} et {@code fields} optionnel)
 * sans jamais exposer de trace, de requête SQL ou de donnée interne.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String GENERIC_INTERNAL_ERROR = "Une erreur interne est survenue.";
    private static final String UNAUTHENTICATED_MESSAGE = "Votre session a expiré. Reconnectez-vous.";
    private static final String FORBIDDEN_MESSAGE = "Vous n’avez pas accès à cette ressource.";

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiError> handleBusiness(BusinessException ex) {
        return ResponseEntity
            .status(ex.type().httpStatus())
            .body(new ApiError(ex.getMessage(), ex.fields()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(new ApiError(Messages.INVALID_INPUT, fields));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiError> handleBadPayload(Exception ex) {
        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(ApiError.of(Messages.INVALID_INPUT));
    }

    @ExceptionHandler({
        ObjectOptimisticLockingFailureException.class,
        PessimisticLockingFailureException.class,
        CannotAcquireLockException.class
    })
    public ResponseEntity<ApiError> handleLockConflict(Exception ex) {
        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .body(ApiError.of(Messages.SHEET_CHANGED));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrity(DataIntegrityViolationException ex) {
        String detail = rootCauseMessage(ex);
        if (detail.contains("uk_users_email")) {
            return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(new ApiError(Messages.EMAIL_TAKEN, Map.of("email", Messages.EMAIL_TAKEN_FIELD)));
        }
        if (detail.contains("uk_students_registration")) {
            return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(new ApiError(Messages.REGISTRATION_TAKEN, Map.of("registration", Messages.REGISTRATION_TAKEN_FIELD)));
        }
        if (detail.contains("uk_attendance_session_student")) {
            return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(ApiError.of(Messages.SHEET_CHANGED));
        }
        log.error("Erreur d'intégrité SQL non mappée", ex);
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiError.of(GENERIC_INTERNAL_ERROR));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleAuthentication(AuthenticationException ex) {
        String message = ex instanceof BadCredentialsException ? ex.getMessage() : UNAUTHENTICATED_MESSAGE;
        return ResponseEntity
            .status(HttpStatus.UNAUTHORIZED)
            .body(ApiError.of(message));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity
            .status(HttpStatus.FORBIDDEN)
            .body(ApiError.of(FORBIDDEN_MESSAGE));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex) {
        log.error("Erreur interne inattendue", ex);
        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiError.of(GENERIC_INTERNAL_ERROR));
    }

    private static String rootCauseMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null ? "" : message.toLowerCase(Locale.ROOT);
    }
}
