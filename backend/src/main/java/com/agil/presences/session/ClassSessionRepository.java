package com.agil.presences.session;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Les lectures destinées aux vues chargent classe et enseignant dans la même requête : la vue {@code Session}
 * expose {@code className} et {@code teacherName}. Cela évite les requêtes N+1.
 */
public interface ClassSessionRepository extends JpaRepository<ClassSession, UUID> {

    /** Détail d'une séance (GET /sessions/:id). */
    @EntityGraph(attributePaths = {"classGroup", "teacher"})
    Optional<ClassSession> findWithDetailsById(UUID id);

    /**
     * Chargement pour l'enregistrement d'une feuille : verrou de ligne ({@code SELECT … FOR UPDATE}) et incrément
     * immédiat de {@code revision}. Les enregistrements concurrents d'une même feuille sont ainsi sérialisés,
     * et la nouvelle révision peut être renvoyée au frontend. À appeler en début de transaction.
     */
    @Lock(LockModeType.PESSIMISTIC_FORCE_INCREMENT)
    @Query("select s from ClassSession s where s.id = :id")
    Optional<ClassSession> findByIdForAttendanceUpdate(@Param("id") UUID id);

    /**
     * Chargement pour une transition (ouverture ou clôture) : verrou de ligne sans incrément forcé. La modification
     * d'état incrémente {@code revision} une seule fois, par {@code @Version}, comme le mock. Le verrou attend la fin
     * d'un enregistrement de feuille en cours, puis relit l'état confirmé.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ClassSession s where s.id = :id")
    Optional<ClassSession> findByIdForUpdate(@Param("id") UUID id);

    /** Séances d'une classe, les plus récentes d'abord (ClassDetail.sessions). */
    @Query("""
        select s from ClassSession s join fetch s.classGroup join fetch s.teacher
        where s.classGroup.id = :classId
        order by s.sessionDate desc, s.startsAt desc""")
    List<ClassSession> findByClassIdWithDetails(@Param("classId") UUID classId);

    /** Séances récentes d'un périmètre de classes (Statistics.recentSessions, 5 dans le mock). */
    @Query("""
        select s from ClassSession s join fetch s.classGroup join fetch s.teacher
        where s.classGroup.id in :classIds
        order by s.sessionDate desc, s.startsAt desc""")
    List<ClassSession> findRecentInClasses(@Param("classIds") Collection<UUID> classIds, Limit limit);

    /** Enseignants des séances non clôturées d'une classe (mock : checkAssignment, 409). */
    @Query("select distinct s.teacher.id from ClassSession s where s.classGroup.id = :classId and s.status <> :status")
    List<UUID> findTeacherIdsOfSessionsNotIn(@Param("classId") UUID classId, @Param("status") SessionStatus status);

    /** Un compte reste nécessaire à des séances non clôturées (mock : PATCH /users/:id, 409). */
    boolean existsByTeacherIdAndStatusNot(UUID teacherId, SessionStatus status);

    /** Présence de l'étudiant dans la liste figée d'une séance du périmètre (historique, mock : history). */
    @Query("""
        select count(s) > 0 from ClassSession s
        where s.classGroup.id in :classIds and :studentId member of s.rosterStudentIds""")
    boolean existsWithStudentInRoster(@Param("studentId") UUID studentId, @Param("classIds") Collection<UUID> classIds);

    /** Nombre de séances clôturées par classe (statistiques). */
    @Query("""
        select s.classGroup.id as classId, count(s.id) as total from ClassSession s
        where s.classGroup.id in :classIds and s.status = com.agil.presences.session.SessionStatus.CLOTUREE
        group by s.classGroup.id""")
    List<ClassClosedSessionCount> countClosedSessionsByClass(@Param("classIds") Collection<UUID> classIds);

    interface ClassClosedSessionCount {
        UUID getClassId();
        long getTotal();
    }
}
