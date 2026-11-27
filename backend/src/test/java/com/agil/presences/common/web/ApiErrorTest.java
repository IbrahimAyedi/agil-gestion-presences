package com.agil.presences.common.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Le format d'erreur doit correspondre exactement à ce que lit frontend/src/lib/api.ts. */
class ApiErrorTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void omitsEmptyFields() throws Exception {
        assertThat(mapper.writeValueAsString(ApiError.of("Cette ressource est introuvable.")))
            .isEqualTo("{\"message\":\"Cette ressource est introuvable.\"}");
    }

    @Test
    void serializesFieldErrorsAsStringMap() throws Exception {
        ApiError error = new ApiError("Vérifiez les informations saisies.",
            Map.of("registration", "Ce numéro est déjà attribué."));
        assertThat(mapper.readTree(mapper.writeValueAsString(error)).get("fields").get("registration").asText())
            .isEqualTo("Ce numéro est déjà attribué.");
    }
}
