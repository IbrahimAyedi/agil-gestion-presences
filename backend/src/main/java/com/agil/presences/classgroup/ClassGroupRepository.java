package com.agil.presences.classgroup;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClassGroupRepository extends JpaRepository<ClassGroup, UUID> {

    /** Toutes les classes avec leurs enseignants, en une requête (ADMIN, RESPONSABLE). */
    @EntityGraph(attributePaths = "teacherIds")
    List<ClassGroup> findAllByOrderByNameAsc();

    /** Classes affectées à un enseignant, avec tous leurs enseignants (mock : visibleGroups). */
    @EntityGraph(attributePaths = "teacherIds")
    @Query("select c from ClassGroup c where :teacherId member of c.teacherIds order by c.name")
    List<ClassGroup> findAssignedTo(@Param("teacherId") UUID teacherId);

    /** Identifiants de toutes les classes (périmètre ADMIN et RESPONSABLE). */
    @Query("select c.id from ClassGroup c")
    List<UUID> findAllIds();

    /** Identifiants des classes affectées à un enseignant. */
    @Query("select c.id from ClassGroup c where :teacherId member of c.teacherIds")
    List<UUID> findIdsAssignedTo(@Param("teacherId") UUID teacherId);

    /**
     * Verrou de ligne sur la classe : sérialise les inscriptions concurrentes d'une même classe, dont le
     * non-chevauchement est vérifié par le service et non par une contrainte SQL.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ClassGroup c where c.id = :id")
    Optional<ClassGroup> findByIdForUpdate(@Param("id") UUID id);

    /** Contrôle de périmètre sans charger la classe (mock : getGroup, 403). */
    @Query("select count(c) > 0 from ClassGroup c where c.id = :classId and :teacherId member of c.teacherIds")
    boolean isAssigned(@Param("classId") UUID classId, @Param("teacherId") UUID teacherId);
}
