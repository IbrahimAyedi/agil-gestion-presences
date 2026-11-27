package com.agil.presences;

import jakarta.persistence.EntityManagerFactory;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Hibernate doit valider le schéma créé par Flyway, sans jamais le modifier. Le démarrage du contexte échouerait
 * avec une SchemaManagementException si une entité ne correspondait pas à V1. Ce test vérifie en plus le mode
 * utilisé et l'intégrité de la migration.
 */
@IntegrationTest
class SchemaValidationIT {

    @Autowired
    EntityManagerFactory emf;

    @Autowired
    Flyway flyway;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void hibernateOnlyValidatesTheSchema() {
        assertThat(emf.getProperties()).containsEntry("hibernate.hbm2ddl.auto", "validate");
    }

    @Test
    void allTablesAreMapped() {
        List<String> entities = emf.getMetamodel().getEntities().stream().map(type -> type.getName()).sorted().toList();
        assertThat(entities).containsExactly(
            "AttendanceRecord", "ClassGroup", "ClassSession", "Enrollment", "Student", "UserAccount");
    }

    @Test
    void flywayHistoryIsIntactAndOnlyV1IsApplied() {
        assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
        assertThat(jdbc.queryForList("SELECT version FROM flyway_schema_history ORDER BY installed_rank", String.class))
            .containsExactly("1");
    }
}
