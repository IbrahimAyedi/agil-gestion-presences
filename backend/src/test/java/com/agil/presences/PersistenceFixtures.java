package com.agil.presences;

import com.agil.presences.attendance.AttendanceRecord;
import com.agil.presences.attendance.AttendanceStatus;
import com.agil.presences.classgroup.ClassGroup;
import com.agil.presences.common.persistence.BaseEntity;
import com.agil.presences.enrollment.Enrollment;
import com.agil.presences.session.ClassSession;
import com.agil.presences.student.Student;
import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.springframework.boot.test.context.TestComponent;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/** Jeu de données synthétique pour les tests de persistance, et comptage des requêtes SQL. */
@TestComponent
public class PersistenceFixtures {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    private final EntityManager em;
    private final EntityManagerFactory emf;

    public PersistenceFixtures(EntityManager em, EntityManagerFactory emf) {
        this.em = em;
        this.emf = emf;
    }

    public UserAccount user(Role role) {
        int n = SEQUENCE.incrementAndGet();
        return persist(new UserAccount("Compte " + n, "compte" + n + "@agil.example", "{bcrypt}hash", role));
    }

    public ClassGroup group(String name, UserAccount... teachers) {
        ClassGroup group = new ClassGroup(name, "2e année", "Informatique");
        group.replaceTeachers(List.of(teachers).stream().map(UserAccount::getId).toList());
        return persist(group);
    }

    public Student student() {
        int n = SEQUENCE.incrementAndGet();
        return persist(new Student("TS-" + n, "Prénom" + n, "Nom" + n, null));
    }

    public Enrollment enroll(ClassGroup group, Student student, LocalDate from, LocalDate endedOn) {
        Enrollment enrollment = new Enrollment(group, student, from);
        if (endedOn != null) enrollment.end(endedOn);
        return persist(enrollment);
    }

    public ClassSession session(ClassGroup group, UserAccount teacher, LocalDate date) {
        return persist(new ClassSession(group, teacher, date, LocalTime.of(9, 0), LocalTime.of(10, 30), "Conception agile"));
    }

    public ClassSession openSession(ClassGroup group, UserAccount teacher, LocalDate date, Collection<Student> roster) {
        ClassSession session = session(group, teacher, date);
        session.open(roster.stream().map(Student::getId).toList(), Instant.parse("2026-11-26T09:00:00Z"));
        flush();
        return session;
    }

    public AttendanceRecord mark(ClassSession session, Student student, AttendanceStatus status, UserAccount by) {
        return persist(new AttendanceRecord(session, student, status, Instant.parse("2026-11-26T09:05:00Z"), by));
    }

    public <T> T persist(T entity) {
        em.persist(entity);
        em.flush();
        return entity;
    }

    public void flush() {
        em.flush();
    }

    /** Vide le contexte de persistance pour forcer de vraies lectures en base. */
    public void flushAndClear() {
        em.flush();
        em.clear();
    }

    public Statistics statistics() {
        Statistics statistics = emf.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        return statistics;
    }

    public static Set<UUID> ids(Collection<? extends BaseEntity> entities) {
        return Set.copyOf(entities.stream().map(BaseEntity::getId).toList());
    }
}
