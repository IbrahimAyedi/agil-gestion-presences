package com.agil.presences.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    /** Connexion : adresse sans tenir compte de la casse (mock : login). */
    Optional<UserAccount> findByEmailIgnoreCase(String email);

    /** Doublon d'adresse à la création (mock : duplicateEmail). */
    boolean existsByEmailIgnoreCase(String email);

    /** Doublon d'adresse à la modification, en excluant le compte modifié. */
    boolean existsByEmailIgnoreCaseAndIdNot(String email, UUID id);

    List<UserAccount> findAllByOrderByNameAsc();

    /** Affectation d'enseignants : seuls des comptes ENSEIGNANT actifs (mock : checkAssignment). */
    List<UserAccount> findByIdInAndRoleAndActiveTrue(Iterable<UUID> ids, Role role);
}
