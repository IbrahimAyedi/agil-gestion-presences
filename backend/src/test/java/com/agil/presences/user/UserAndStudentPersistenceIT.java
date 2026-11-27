package com.agil.presences.user;

import com.agil.presences.PersistenceFixtures;
import com.agil.presences.PersistenceTest;
import com.agil.presences.student.Student;
import com.agil.presences.student.StudentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@PersistenceTest
class UserAndStudentPersistenceIT {

    @Autowired PersistenceFixtures fixtures;
    @Autowired UserAccountRepository users;
    @Autowired StudentRepository students;
    @Autowired JdbcTemplate jdbc;

    @Test
    void userIsPersistedWithGeneratedUuidTimestampsAndRoleAsText() {
        UserAccount saved = users.saveAndFlush(new UserAccount("Nadia Test", "Nadia.Test@agil.example", "{bcrypt}x", Role.ENSEIGNANT));
        fixtures.flushAndClear();

        UserAccount reloaded = users.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getId()).isNotNull();
        assertThat(reloaded.isActive()).isTrue();
        assertThat(reloaded.getCreatedAt()).isNotNull();
        assertThat(reloaded.getUpdatedAt()).isNotNull();
        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, saved.getId()))
            .isEqualTo("ENSEIGNANT");
    }

    @Test
    void emailLookupsIgnoreCase() {
        UserAccount account = users.saveAndFlush(new UserAccount("Leïla Test", "admin.test@agil.example", "{bcrypt}x", Role.ADMIN));

        assertThat(users.findByEmailIgnoreCase("ADMIN.Test@agil.example")).contains(account);
        assertThat(users.existsByEmailIgnoreCase("Admin.Test@AGIL.example")).isTrue();
        assertThat(users.existsByEmailIgnoreCaseAndIdNot("admin.test@agil.example", account.getId())).isFalse();
    }

    @Test
    void duplicateEmailIsRejectedByDatabaseThroughRepository() {
        users.saveAndFlush(new UserAccount("A", "double@agil.example", "{bcrypt}x", Role.ADMIN));
        assertThatThrownBy(() -> users.saveAndFlush(new UserAccount("B", "DOUBLE@agil.example", "{bcrypt}x", Role.ADMIN)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void onlyActiveTeachersAreReturnedForAssignment() {
        UserAccount teacher = fixtures.user(Role.ENSEIGNANT);
        UserAccount inactive = fixtures.user(Role.ENSEIGNANT);
        inactive.setActive(false);
        UserAccount manager = fixtures.user(Role.RESPONSABLE);
        fixtures.flush();

        assertThat(users.findByIdInAndRoleAndActiveTrue(List.of(teacher.getId(), inactive.getId(), manager.getId()), Role.ENSEIGNANT))
            .containsExactly(teacher);
    }

    @Test
    void studentWithoutEmailIsStoredAsNull() {
        Student student = students.saveAndFlush(new Student("AG-9001", "Inès", "Trabelsi", null));
        fixtures.flushAndClear();

        Student reloaded = students.findById(student.getId()).orElseThrow();
        assertThat(reloaded.getEmail()).isNull();
        assertThat(reloaded.isActive()).isTrue();
    }

    @Test
    void registrationLookupsIgnoreCaseAndDuplicatesAreRejected() {
        Student student = students.saveAndFlush(new Student("AG-9002", "Yassine", "Jaziri", "y@agil.example"));

        assertThat(students.existsByRegistrationIgnoreCase("ag-9002")).isTrue();
        assertThat(students.existsByRegistrationIgnoreCaseAndIdNot("AG-9002", student.getId())).isFalse();
        assertThatThrownBy(() -> students.saveAndFlush(new Student("ag-9002", "Autre", "Personne", null)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }
}
