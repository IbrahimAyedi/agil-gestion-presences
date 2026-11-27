package com.agil.presences.session;

import com.agil.presences.PersistenceFixtures;
import com.agil.presences.PersistenceTest;
import com.agil.presences.attendance.AttendanceRecord;
import com.agil.presences.attendance.AttendanceRecordRepository;
import com.agil.presences.attendance.AttendanceStatus;
import com.agil.presences.classgroup.ClassGroup;
import com.agil.presences.student.Student;
import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.OptimisticLockException;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@PersistenceTest
class SessionAndAttendancePersistenceIT {

    static final LocalDate DAY = LocalDate.of(2026, 11, 26);

    @Autowired PersistenceFixtures fixtures;
    @Autowired ClassSessionRepository sessions;
    @Autowired AttendanceRecordRepository attendance;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;

    UserAccount teacher;
    ClassGroup group;
    Student first;
    Student second;

    @BeforeEach
    void setUp() {
        teacher = fixtures.user(Role.ENSEIGNANT);
        group = fixtures.group("L2 Informatique", teacher);
        first = fixtures.student();
        second = fixtures.student();
    }

    @Test
    void newSessionIsPlannedWithRevisionZero() {
        ClassSession session = fixtures.session(group, teacher, DAY);
        fixtures.flushAndClear();

        ClassSession reloaded = sessions.findById(session.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(SessionStatus.PLANIFIEE);
        assertThat(reloaded.getRevision()).isZero();
        assertThat(reloaded.getRosterStudentIds()).isEmpty();
        assertThat(jdbc.queryForObject("SELECT status FROM class_sessions WHERE id = ?", String.class, session.getId()))
            .isEqualTo("PLANIFIEE");
    }

    @Test
    void openingFreezesRosterAndIncrementsRevision() {
        ClassSession session = fixtures.openSession(group, teacher, DAY, List.of(first, second));
        fixtures.flushAndClear();

        ClassSession reloaded = sessions.findById(session.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(SessionStatus.OUVERTE);
        assertThat(reloaded.getRevision()).isEqualTo(1);
        assertThat(reloaded.getOpenedAt()).isNotNull();
        assertThat(reloaded.getRosterStudentIds()).containsExactlyInAnyOrder(first.getId(), second.getId());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM session_roster WHERE session_id = ?", Integer.class, session.getId()))
            .isEqualTo(2);
    }

    @Test
    void invalidTransitionsAreGuardedByTheEntity() {
        ClassSession planned = fixtures.session(group, teacher, DAY);
        assertThatThrownBy(() -> planned.close(Instant.now())).isInstanceOf(IllegalStateException.class);

        ClassSession open = fixtures.openSession(group, teacher, DAY, List.of(first));
        assertThatThrownBy(() -> open.open(List.of(), Instant.now())).isInstanceOf(IllegalStateException.class);
        open.close(Instant.now());
        fixtures.flush();
        assertThat(open.getRevision()).isEqualTo(2);
    }

    @Test
    void lockedLoadForAttendanceRaisesRevisionImmediately() {
        ClassSession session = fixtures.openSession(group, teacher, DAY, List.of(first));
        int before = session.getRevision();
        fixtures.flushAndClear();   // comme au début d'une transaction de service

        ClassSession locked = sessions.findByIdForAttendanceUpdate(session.getId()).orElseThrow();

        // La nouvelle révision est connue avant le commit : elle peut être renvoyée dans la réponse de la feuille.
        assertThat(locked.getRevision()).isEqualTo(before + 1);
        assertThat(jdbc.queryForObject("SELECT revision FROM class_sessions WHERE id = ?", Integer.class, session.getId()))
            .isEqualTo(before + 1);
    }

    @Test
    void optimisticForceIncrementIsDeferredToCommitSoItCannotFeedTheResponse() {
        ClassSession session = fixtures.openSession(group, teacher, DAY, List.of(first));
        int before = session.getRevision();
        fixtures.flushAndClear();

        em.lock(em.find(ClassSession.class, session.getId()), LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        fixtures.flush();

        assertThat(jdbc.queryForObject("SELECT revision FROM class_sessions WHERE id = ?", Integer.class, session.getId()))
            .isEqualTo(before);
    }

    @Test
    void concurrentModificationIsDetected() {
        ClassSession session = fixtures.openSession(group, teacher, DAY, List.of(first));
        // Une autre transaction a enregistré la séance entre-temps.
        jdbc.update("UPDATE class_sessions SET revision = revision + 1 WHERE id = ?", session.getId());

        session.close(Instant.now());
        assertThatThrownBy(fixtures::flush).isInstanceOf(OptimisticLockException.class);
    }

    @Test
    void attendanceIsPersistedAndStatusChangeUpdatesRecordedAtOnlyWhenChanged() {
        ClassSession session = fixtures.openSession(group, teacher, DAY, List.of(first));
        AttendanceRecord record = fixtures.mark(session, first, AttendanceStatus.RETARD, teacher);
        Instant firstRecording = record.getRecordedAt();

        assertThat(record.changeStatus(AttendanceStatus.RETARD, Instant.parse("2026-11-26T09:30:00Z"), teacher)).isFalse();
        assertThat(record.getRecordedAt()).isEqualTo(firstRecording);
        assertThat(record.changeStatus(AttendanceStatus.PRESENT, Instant.parse("2026-11-26T09:30:00Z"), teacher)).isTrue();
        fixtures.flushAndClear();

        AttendanceRecord reloaded = attendance.findById(record.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(AttendanceStatus.PRESENT);
        assertThat(reloaded.getRecordedAt()).isEqualTo(Instant.parse("2026-11-26T09:30:00Z"));
        assertThat(reloaded.isJustified()).isFalse();
    }

    @Test
    void duplicateAttendanceForSameStudentAndSessionIsRejected() {
        ClassSession session = fixtures.openSession(group, teacher, DAY, List.of(first));
        attendance.saveAndFlush(new AttendanceRecord(session, first, AttendanceStatus.PRESENT, Instant.now(), teacher));

        assertThatThrownBy(() -> attendance.saveAndFlush(
            new AttendanceRecord(session, first, AttendanceStatus.ABSENT, Instant.now(), teacher)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void attendanceOutsideFrozenRosterIsRejected() {
        ClassSession session = fixtures.openSession(group, teacher, DAY, List.of(first));

        assertThatThrownBy(() -> attendance.saveAndFlush(
            new AttendanceRecord(session, second, AttendanceStatus.PRESENT, Instant.now(), teacher)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sheetReadExposesStudentIdsWithoutLoadingStudents() {
        ClassSession session = fixtures.openSession(group, teacher, DAY, List.of(first, second));
        fixtures.mark(session, first, AttendanceStatus.PRESENT, teacher);
        fixtures.mark(session, second, AttendanceStatus.ABSENT, teacher);
        fixtures.flushAndClear();
        Statistics stats = fixtures.statistics();

        List<UUID> marked = attendance.findBySessionId(session.getId()).stream().map(row -> row.getStudent().getId()).toList();

        assertThat(marked).containsExactlyInAnyOrder(first.getId(), second.getId());
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void sessionListingsLoadClassAndTeacherInOneQuery() {
        UserAccount substitute = fixtures.user(Role.ENSEIGNANT);
        group.replaceTeachers(List.of(teacher.getId(), substitute.getId()));
        fixtures.session(group, teacher, DAY.minusDays(2));
        fixtures.session(group, substitute, DAY.minusDays(1));
        fixtures.session(group, teacher, DAY);
        fixtures.flushAndClear();

        Statistics stats = fixtures.statistics();
        List<ClassSession> rows = sessions.findByClassIdWithDetails(group.getId());
        rows.forEach(row -> assertThat(row.getClassGroup().getName() + row.getTeacher().getName()).isNotBlank());
        assertThat(rows).extracting(ClassSession::getSessionDate).containsExactly(DAY, DAY.minusDays(1), DAY.minusDays(2));
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);

        stats.clear();
        List<ClassSession> recent = sessions.findRecentInClasses(List.of(group.getId()), Limit.of(2));
        recent.forEach(row -> assertThat(row.getTeacher().getName()).isNotBlank());
        assertThat(recent).hasSize(2);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);

        stats.clear();
        ClassSession detail = sessions.findWithDetailsById(rows.getFirst().getId()).orElseThrow();
        assertThat(detail.getClassGroup().getName() + detail.getTeacher().getName()).isNotBlank();
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void historyLoadsSessionAndClassAndRespectsScope() {
        ClassGroup otherGroup = fixtures.group("L3 Réseaux", teacher);
        ClassSession here = fixtures.openSession(group, teacher, DAY.minusDays(1), List.of(first));
        ClassSession there = fixtures.openSession(otherGroup, teacher, DAY, List.of(first));
        fixtures.mark(here, first, AttendanceStatus.PRESENT, teacher);
        fixtures.mark(there, first, AttendanceStatus.ABSENT, teacher);
        fixtures.flushAndClear();
        Statistics stats = fixtures.statistics();

        List<AttendanceRecord> all = attendance.findHistory(first.getId(), List.of(group.getId(), otherGroup.getId()));
        all.forEach(row -> assertThat(row.getSession().getSubject() + row.getSession().getClassGroup().getName()).isNotBlank());
        assertThat(all).extracting(row -> row.getSession().getId()).containsExactly(there.getId(), here.getId());
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);

        assertThat(attendance.findHistory(first.getId(), List.of(group.getId())))
            .extracting(row -> row.getSession().getId()).containsExactly(here.getId());
    }

    @Test
    void scopeAndAssignmentQueries() {
        UserAccount other = fixtures.user(Role.ENSEIGNANT);
        fixtures.openSession(group, teacher, DAY, List.of(first));
        ClassSession closed = fixtures.openSession(group, other, DAY.minusDays(7), List.of(second));
        closed.close(Instant.now());
        fixtures.flushAndClear();

        assertThat(sessions.findTeacherIdsOfSessionsNotIn(group.getId(), SessionStatus.CLOTUREE))
            .containsExactly(teacher.getId());
        assertThat(sessions.existsByTeacherIdAndStatusNot(teacher.getId(), SessionStatus.CLOTUREE)).isTrue();
        assertThat(sessions.existsByTeacherIdAndStatusNot(other.getId(), SessionStatus.CLOTUREE)).isFalse();
        assertThat(sessions.existsWithStudentInRoster(first.getId(), List.of(group.getId()))).isTrue();
        assertThat(sessions.existsWithStudentInRoster(first.getId(), List.of(UUID.randomUUID()))).isFalse();
    }
}
