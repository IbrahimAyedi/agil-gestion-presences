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
}
