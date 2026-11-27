package com.agil.presences.classgroup;

import com.agil.presences.PersistenceFixtures;
import com.agil.presences.PersistenceTest;
import com.agil.presences.enrollment.Enrollment;
import com.agil.presences.enrollment.EnrollmentRepository;
import com.agil.presences.enrollment.EnrollmentRepository.ClassStudentCount;
import com.agil.presences.student.Student;
import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@PersistenceTest
class ClassAndEnrollmentPersistenceIT {

    static final LocalDate SEPT = LocalDate.of(2026, 9, 14);
    static final LocalDate DAY = LocalDate.of(2026, 11, 26);

    @Autowired PersistenceFixtures fixtures;
    @Autowired ClassGroupRepository classes;
    @Autowired EnrollmentRepository enrollments;
    @Autowired JdbcTemplate jdbc;

    @Test
    void teacherIdsArePersistedInJoinTable() {
        UserAccount teacher = fixtures.user(Role.ENSEIGNANT);
        ClassGroup group = fixtures.group("L2 Informatique", teacher);
        fixtures.flushAndClear();

        assertThat(jdbc.queryForList("SELECT teacher_id FROM class_teachers WHERE class_id = ?", UUID.class, group.getId()))
            .containsExactly(teacher.getId());
        ClassGroup reloaded = classes.findById(group.getId()).orElseThrow();
        assertThat(reloaded.getTeacherIds()).containsExactly(teacher.getId());
        assertThat(reloaded.isArchived()).isFalse();
    }

    @Test
    void replacingTeachersUpdatesJoinTable() {
        UserAccount first = fixtures.user(Role.ENSEIGNANT);
        UserAccount second = fixtures.user(Role.ENSEIGNANT);
        ClassGroup group = fixtures.group("L1 Gestion", first);

        group.replaceTeachers(List.of(second.getId()));
        fixtures.flush();

        assertThat(jdbc.queryForList("SELECT teacher_id FROM class_teachers WHERE class_id = ?", UUID.class, group.getId()))
            .containsExactly(second.getId());
    }

    @Test
    void teacherSeesOnlyAssignedClasses() {
        UserAccount teacher = fixtures.user(Role.ENSEIGNANT);
        UserAccount colleague = fixtures.user(Role.ENSEIGNANT);
        ClassGroup mine = fixtures.group("A - mine", teacher);
        ClassGroup shared = fixtures.group("B - partagée", teacher, colleague);
        ClassGroup other = fixtures.group("C - collègue", colleague);
        fixtures.flushAndClear();

        assertThat(classes.findAssignedTo(teacher.getId())).containsExactly(mine, shared);
        assertThat(classes.isAssigned(mine.getId(), teacher.getId())).isTrue();
        assertThat(classes.isAssigned(other.getId(), teacher.getId())).isFalse();
    }

    @Test
    void listingClassesWithTeachersUsesASingleQuery() {
        UserAccount teacher = fixtures.user(Role.ENSEIGNANT);
        for (int i = 0; i < 5; i++) fixtures.group("Classe " + i, teacher);
        fixtures.flushAndClear();
        Statistics stats = fixtures.statistics();

        List<ClassGroup> all = classes.findAllByOrderByNameAsc();
        all.forEach(group -> assertThat(group.getTeacherIds()).containsExactly(teacher.getId()));

        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void eligibilityFollowsMockPeriodConvention() {
        ClassGroup group = fixtures.group("L2 Informatique");
        ClassGroup otherGroup = fixtures.group("L3 Réseaux");
        Student enrolled = fixtures.student();
        Student startsToday = fixtures.student();
        Student future = fixtures.student();
        Student endedToday = fixtures.student();
        Student endsTomorrow = fixtures.student();
        Student inactive = fixtures.student();
        Student elsewhere = fixtures.student();
        fixtures.enroll(group, enrolled, SEPT, null);
        fixtures.enroll(group, startsToday, DAY, null);
        fixtures.enroll(group, future, DAY.plusDays(1), null);
        fixtures.enroll(group, endedToday, SEPT, DAY);              // fin exclue
        fixtures.enroll(group, endsTomorrow, SEPT, DAY.plusDays(1));
        fixtures.enroll(group, inactive, SEPT, null);
        inactive.setActive(false);
        fixtures.enroll(otherGroup, elsewhere, SEPT, null);
        fixtures.flushAndClear();

        assertThat(enrollments.findEligibleStudentIds(group.getId(), DAY))
            .containsExactlyInAnyOrder(enrolled.getId(), startsToday.getId(), endsTomorrow.getId());

        Map<UUID, Long> counts = enrollments.countActiveStudents(List.of(group.getId(), otherGroup.getId()), DAY).stream()
            .collect(Collectors.toMap(ClassStudentCount::getClassId, ClassStudentCount::getTotal));
        assertThat(counts).containsEntry(group.getId(), 3L).containsEntry(otherGroup.getId(), 1L);
    }

    @Test
    void overlapDetectionMatchesMock() {
        ClassGroup group = fixtures.group("L1 Gestion");
        Student closed = fixtures.student();
        Student open = fixtures.student();
        fixtures.enroll(group, closed, SEPT, DAY);
        fixtures.enroll(group, open, SEPT, null);
        fixtures.flushAndClear();

        assertThat(enrollments.existsOverlapping(group.getId(), closed.getId(), DAY)).isFalse();
        assertThat(enrollments.existsOverlapping(group.getId(), closed.getId(), DAY.minusDays(1))).isTrue();
        assertThat(enrollments.existsOverlapping(group.getId(), open.getId(), DAY.plusYears(1))).isTrue();
    }

    @Test
    void enrollmentsOfAClassAreLoadedWithStudentsInOneQuery() {
        ClassGroup group = fixtures.group("L2 Marketing");
        for (int i = 0; i < 4; i++) fixtures.enroll(group, fixtures.student(), SEPT, null);
        fixtures.flushAndClear();
        Statistics stats = fixtures.statistics();

        List<Enrollment> rows = enrollments.findByClassIdWithStudent(group.getId());
        rows.forEach(row -> assertThat(row.getStudent().getRegistration()).startsWith("TS-"));

        assertThat(rows).hasSize(4);
        assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void endingAnEnrollmentKeepsHistory() {
        ClassGroup group = fixtures.group("L2 Informatique");
        Student student = fixtures.student();
        Enrollment enrollment = fixtures.enroll(group, student, SEPT, null);

        enrollment.end(DAY);
        fixtures.flushAndClear();

        Enrollment reloaded = enrollments.findInClassWithStudent(enrollment.getId(), group.getId()).orElseThrow();
        assertThat(reloaded.getEndedOn()).isEqualTo(DAY);
        assertThat(reloaded.getEnrolledOn()).isEqualTo(SEPT);
        assertThat(enrollments.existsForStudentInClasses(student.getId(), List.of(group.getId()))).isTrue();
    }
}
