package com.agil.presences;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Vérifie que les règles d'intégrité critiques sont garanties par la base,
 * indépendamment des contrôles des services. Chaque test est annulé en fin d'exécution.
 */
@IntegrationTest
@Transactional
class SchemaConstraintsIT {

    @Autowired
    JdbcTemplate jdbc;

    UUID teacher;
    UUID group;
    UUID student;
    UUID session;

    @BeforeEach
    void seed() {
        teacher = insertUser("enseignant.test@agil.example");
        group = UUID.randomUUID();
        jdbc.update("INSERT INTO classes (id, name, level, program) VALUES (?, 'L2 Test', '2e année', 'Informatique')", group);
        student = insertStudent("TS-0001");
        session = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO class_sessions (id, class_id, teacher_id, session_date, starts_at, ends_at, subject, status)
            VALUES (?, ?, ?, DATE '2026-11-26', TIME '09:00', TIME '10:30', 'Conception agile', 'OUVERTE')""",
            session, group, teacher);
        jdbc.update("INSERT INTO session_roster (session_id, student_id) VALUES (?, ?)", session, student);
    }

    @Test
    void registrationIsUniqueIgnoringCase() {
        assertThatThrownBy(() -> insertStudent("ts-0001")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void userEmailIsUniqueIgnoringCase() {
        assertThatThrownBy(() -> insertUser("Enseignant.Test@AGIL.example"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void onlyOneAttendancePerStudentAndSession() {
        insertAttendance(student, "PRESENT");
        assertThatThrownBy(() -> insertAttendance(student, "ABSENT"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void attendanceRequiresStudentInFrozenRoster() {
        UUID outsider = insertStudent("TS-0002");
        assertThatThrownBy(() -> insertAttendance(outsider, "PRESENT"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void attendanceStatusIsRestrictedToContractValues() {
        assertThatCode(() -> insertAttendance(student, "RETARD")).doesNotThrowAnyException();
        UUID other = insertStudent("TS-0003");
        jdbc.update("INSERT INTO session_roster (session_id, student_id) VALUES (?, ?)", session, other);
        assertThatThrownBy(() -> insertAttendance(other, "EXCUSE"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sessionEndMustFollowStart() {
        assertThatThrownBy(() -> jdbc.update("""
            INSERT INTO class_sessions (id, class_id, teacher_id, session_date, starts_at, ends_at, subject)
            VALUES (?, ?, ?, DATE '2026-11-27', TIME '10:00', TIME '10:00', 'Atelier')""",
            UUID.randomUUID(), group, teacher)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void enrollmentEndCannotPrecedeStart() {
        assertThatThrownBy(() -> jdbc.update("""
            INSERT INTO enrollments (id, class_id, student_id, enrolled_on, ended_on)
            VALUES (?, ?, ?, DATE '2026-09-14', DATE '2026-09-13')""",
            UUID.randomUUID(), group, student)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void unknownRoleIsRejected() {
        assertThatThrownBy(() -> jdbc.update(
            "INSERT INTO users (id, name, email, password_hash, role) VALUES (?, 'X', 'x@agil.example', 'h', 'ETUDIANT')",
            UUID.randomUUID())).isInstanceOf(DataIntegrityViolationException.class);
    }

    private UUID insertUser(String email) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, name, email, password_hash, role) VALUES (?, 'Compte Test', ?, 'hash', 'ENSEIGNANT')",
            id, email);
        return id;
    }

    private UUID insertStudent(String registration) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO students (id, registration, first_name, last_name) VALUES (?, ?, 'Inès', 'Test')",
            id, registration);
        return id;
    }

    private void insertAttendance(UUID studentId, String status) {
        jdbc.update("""
            INSERT INTO attendance_records (id, session_id, student_id, status, recorded_at)
            VALUES (?, ?, ?, ?, now())""", UUID.randomUUID(), session, studentId, status);
    }
}
