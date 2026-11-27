package com.agil.presences.attendance;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/** Les agrégats statistiques seront ajoutés à l'étape des statistiques. */
public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, UUID> {

    /**
     * Présences d'une séance (AttendanceSheet). L'étudiant n'est pas chargé : {@code getStudent().getId()}
     * lit la clé étrangère sans requête supplémentaire. Les résumés étudiants sont chargés en lot par le service.
     */
    @Query("select a from AttendanceRecord a where a.session.id = :sessionId")
    List<AttendanceRecord> findBySessionId(@Param("sessionId") UUID sessionId);

    /** Historique d'un étudiant dans un périmètre de classes, séance et classe chargées (StudentHistory.entries). */
    @Query("""
        select a from AttendanceRecord a join fetch a.session s join fetch s.classGroup
        where a.student.id = :studentId and s.classGroup.id in :classIds
        order by s.sessionDate desc, s.startsAt desc""")
    List<AttendanceRecord> findHistory(@Param("studentId") UUID studentId, @Param("classIds") Collection<UUID> classIds);

    /** Agrégats de présence par classe sur les séances clôturées. */
    @Query("""
        select s.classGroup.id as classId, a.status as status, a.justified as justified, count(a.id) as total
        from AttendanceRecord a join a.session s
        where s.classGroup.id in :classIds and s.status = com.agil.presences.session.SessionStatus.CLOTUREE
        group by s.classGroup.id, a.status, a.justified""")
    List<ClassAttendanceAggregate> aggregateClosedByClass(@Param("classIds") Collection<UUID> classIds);

    /** Agrégats de présence par étudiant et classe sur les séances clôturées (tableau de bord RESPONSABLE). */
    @Query("""
        select a.student.id as studentId, s.classGroup.name as className, a.status as status,
               a.justified as justified, count(a.id) as total
        from AttendanceRecord a join a.session s
        where s.classGroup.id in :classIds and s.status = com.agil.presences.session.SessionStatus.CLOTUREE
        group by a.student.id, s.classGroup.name, a.status, a.justified""")
    List<StudentAttendanceAggregate> aggregateClosedByStudent(@Param("classIds") Collection<UUID> classIds);

    interface ClassAttendanceAggregate {
        UUID getClassId();
        AttendanceStatus getStatus();
        boolean isJustified();
        long getTotal();
    }

    interface StudentAttendanceAggregate {
        UUID getStudentId();
        String getClassName();
        AttendanceStatus getStatus();
        boolean isJustified();
        long getTotal();
    }
}
