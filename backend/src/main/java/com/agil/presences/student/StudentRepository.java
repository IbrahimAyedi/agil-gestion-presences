package com.agil.presences.student;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StudentRepository extends JpaRepository<Student, UUID> {

    /** Doublon de numéro à la création (RM-01, mock : duplicateStudent). */
    boolean existsByRegistrationIgnoreCase(String registration);

    /** Doublon de numéro à la modification, en excluant l'étudiant modifié. */
    boolean existsByRegistrationIgnoreCaseAndIdNot(String registration, UUID id);

    List<Student> findAllByOrderByLastNameAscFirstNameAsc();
}
