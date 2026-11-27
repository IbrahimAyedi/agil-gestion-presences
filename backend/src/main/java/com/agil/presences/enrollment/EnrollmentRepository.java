package com.agil.presences.enrollment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Convention de période (mock : eligibleStudents, enrollmentStatus) : une inscription est active à la date D
 * si {@code enrolledOn <= D} et ({@code endedOn} est null ou {@code endedOn > D}).
 */
public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID> {

    /** Inscriptions d'une classe avec l'étudiant, en une requête (ClassDetail.enrollments). */
    @Query("""
        select e from Enrollment e join fetch e.student
        where e.classGroup.id = :classId
        order by e.enrolledOn desc, e.student.lastName, e.student.firstName""")
    List<Enrollment> findByClassIdWithStudent(@Param("classId") UUID classId);

    @Query("select e from Enrollment e join fetch e.student where e.id = :id and e.classGroup.id = :classId")
    Optional<Enrollment> findInClassWithStudent(@Param("id") UUID id, @Param("classId") UUID classId);

    /** Chevauchement avec une nouvelle inscription démarrant à {@code from} (mock : overlapping, 409). */
    @Query("""
        select count(e) > 0 from Enrollment e
        where e.classGroup.id = :classId and e.student.id = :studentId
          and (e.endedOn is null or e.endedOn > :from)""")
    boolean existsOverlapping(@Param("classId") UUID classId, @Param("studentId") UUID studentId,
                              @Param("from") LocalDate from);

    /** Étudiants actifs inscrits à la date de la séance (liste figée à l'ouverture). */
    @Query("""
        select distinct e.student.id from Enrollment e
        where e.classGroup.id = :classId and e.student.active = true
          and e.enrolledOn <= :date and (e.endedOn is null or e.endedOn > :date)""")
    List<UUID> findEligibleStudentIds(@Param("classId") UUID classId, @Param("date") LocalDate date);

    /** Effectifs actifs par classe en une requête groupée (ClassGroup.studentCount, mock : groupView). */
    @Query("""
        select e.classGroup.id as classId, count(distinct e.student.id) as total from Enrollment e
        where e.classGroup.id in :classIds and e.student.active = true
          and e.enrolledOn <= :date and (e.endedOn is null or e.endedOn > :date)
        group by e.classGroup.id""")
    List<ClassStudentCount> countActiveStudents(@Param("classIds") Collection<UUID> classIds,
                                                @Param("date") LocalDate date);

    /** Inscriptions de l'étudiant (contrôle de périmètre de l'historique pour un enseignant). */
    @Query("select count(e) > 0 from Enrollment e where e.student.id = :studentId and e.classGroup.id in :classIds")
    boolean existsForStudentInClasses(@Param("studentId") UUID studentId, @Param("classIds") Collection<UUID> classIds);

    interface ClassStudentCount {
        UUID getClassId();
        long getTotal();
    }
}
