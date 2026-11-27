package com.agil.presences.common.web;

import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authentication.BadCredentialsException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void mapsBusinessExceptionsToConfiguredStatusAndFields() {
        BusinessException ex = BusinessException.conflict(
            Messages.EMAIL_TAKEN,
            Map.of("email", Messages.EMAIL_TAKEN_FIELD));

        ResponseEntity<ApiError> response = handler.handleBusiness(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo(Messages.EMAIL_TAKEN);
        assertThat(response.getBody().fields()).containsEntry("email", Messages.EMAIL_TAKEN_FIELD);
    }

    @Test
    void mapsMalformedPayloadToBadRequest() {
        HttpMessageNotReadableException ex = new HttpMessageNotReadableException("bad json", mock(HttpInputMessage.class));

        ResponseEntity<ApiError> response = handler.handleBadPayload(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(ApiError.of(Messages.INVALID_INPUT));
    }

    @Test
    void mapsKnownUniqueConstraintsToConflictWithoutLeakingSql() {
        DataIntegrityViolationException emailEx = new DataIntegrityViolationException(
            "insert into users...", new RuntimeException("ERROR: duplicate key value violates unique constraint \"uk_users_email\""));

        ResponseEntity<ApiError> emailResponse = handler.handleDataIntegrity(emailEx);

        assertThat(emailResponse.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(emailResponse.getBody()).isNotNull();
        assertThat(emailResponse.getBody().message()).isEqualTo(Messages.EMAIL_TAKEN);
        assertThat(emailResponse.getBody().fields()).containsEntry("email", Messages.EMAIL_TAKEN_FIELD);
    }

    @Test
    void mapsUnknownSqlConstraintToGenericInternalError() {
        DataIntegrityViolationException unknownEx = new DataIntegrityViolationException(
            "SELECT secret_sql", new RuntimeException("violates foreign key fk_other_internal"));

        ResponseEntity<ApiError> response = handler.handleDataIntegrity(unknownEx);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).doesNotContain("SELECT").doesNotContain("fk_other_internal");
    }

    @Test
    void mapsLockFailuresToConflict() {
        ResponseEntity<ApiError> opt = handler.handleLockConflict(
            new ObjectOptimisticLockingFailureException("ClassSession", "id"));
        ResponseEntity<ApiError> pess = handler.handleLockConflict(
            new PessimisticLockingFailureException("lock failed"));

        assertThat(opt.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(pess.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void mapsBadCredentialsAndUnexpectedErrorsSafely() {
        ResponseEntity<ApiError> auth = handler.handleAuthentication(
            new BadCredentialsException("Adresse ou mot de passe incorrect."));
        ResponseEntity<ApiError> unexpected = handler.handleUnexpected(
            new RuntimeException("internal jdbc password=secret"));

        assertThat(auth.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(auth.getBody()).isEqualTo(ApiError.of("Adresse ou mot de passe incorrect."));
        assertThat(unexpected.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(unexpected.getBody()).isNotNull();
        assertThat(unexpected.getBody().message()).doesNotContain("secret").doesNotContain("jdbc");
    }
}
