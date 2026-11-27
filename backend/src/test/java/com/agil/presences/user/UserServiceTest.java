package com.agil.presences.user;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.classgroup.ClassGroupRepository;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.ErrorType;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.session.ClassSessionRepository;
import com.agil.presences.session.SessionStatus;
import com.agil.presences.user.UserDtos.CreatedUserView;
import com.agil.presences.user.UserDtos.UserCreateRequest;
import com.agil.presences.user.UserDtos.UserUpdateRequest;
import com.agil.presences.user.UserDtos.UserView;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserServiceTest {

    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final ClassSessionRepository sessions = mock(ClassSessionRepository.class);
    private final AccessPolicy accessPolicy = new AccessPolicy(mock(ClassGroupRepository.class));
    private final PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    private final UserService service = new UserService(users, sessions, accessPolicy, passwordEncoder);

    private final UUID adminId = UUID.randomUUID();
    private final Actor adminActor = new Actor(adminId, Role.ADMIN);
    private final Actor teacherActor = new Actor(UUID.randomUUID(), Role.ENSEIGNANT);
    private final Actor responsableActor = new Actor(UUID.randomUUID(), Role.RESPONSABLE);

    @Test
    void listUsersAllowsAdminAndForbidsOtherRoles() {
        UserAccount account = user(adminId, "Admin", "admin@agil.local", Role.ADMIN, true);
        when(users.findAllByOrderByNameAsc()).thenReturn(List.of(account));

        assertThat(service.listUsers(adminActor)).hasSize(1);
        assertThatThrownBy(() -> service.listUsers(teacherActor))
            .isInstanceOf(BusinessException.class)
            .extracting(ex -> ((BusinessException) ex).type()).isEqualTo(ErrorType.FORBIDDEN);
        assertThatThrownBy(() -> service.listUsers(responsableActor))
            .isInstanceOf(BusinessException.class)
            .extracting(ex -> ((BusinessException) ex).type()).isEqualTo(ErrorType.FORBIDDEN);
    }

    @Test
    void createUserGeneratesSecureTemporaryPasswordAndNormalizesEmail() {
        when(users.existsByEmailIgnoreCase("prof@agil.local")).thenReturn(false);
        when(users.save(any(UserAccount.class))).thenAnswer(inv -> {
            UserAccount saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });

        CreatedUserView created = service.createUser(
            adminActor,
            new UserCreateRequest("  Prof Un ", "  Prof@AGIL.local ", Role.ENSEIGNANT));

        assertThat(created.email()).isEqualTo("prof@agil.local");
        assertThat(created.name()).isEqualTo("Prof Un");
        assertThat(created.role()).isEqualTo(Role.ENSEIGNANT);
        assertThat(created.active()).isTrue();
        assertThat(created.temporaryPassword()).hasSizeGreaterThanOrEqualTo(16);
    }

    @Test
    void createUserRejectsDuplicateEmailCaseInsensitively() {
        when(users.existsByEmailIgnoreCase("prof@agil.local")).thenReturn(true);

        assertThatThrownBy(() -> service.createUser(
            adminActor,
            new UserCreateRequest("Prof", "PROF@agil.local", Role.ENSEIGNANT)))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.EMAIL_TAKEN)
            .extracting(ex -> ((BusinessException) ex).type()).isEqualTo(ErrorType.CONFLICT);
    }

    @Test
    void updateUserAppliesPartialPatchAndProtectsSelfAndLastAdminAndActiveTeacher() {
        UUID otherAdminId = UUID.randomUUID();
        UserAccount selfAdmin = user(adminId, "Admin", "admin@agil.local", Role.ADMIN, true);
        UserAccount otherAdmin = user(otherAdminId, "Admin 2", "admin2@agil.local", Role.ADMIN, true);
        UUID teacherId = UUID.randomUUID();
        UserAccount teacher = user(teacherId, "Prof", "prof@agil.local", Role.ENSEIGNANT, true);

        when(users.findById(adminId)).thenReturn(Optional.of(selfAdmin));
        when(users.findById(otherAdminId)).thenReturn(Optional.of(otherAdmin));
        when(users.findById(teacherId)).thenReturn(Optional.of(teacher));
        when(users.findByRoleAndActiveTrueForUpdate(Role.ADMIN)).thenReturn(List.of(otherAdmin));
        when(sessions.existsByTeacherIdAndStatusNot(teacherId, SessionStatus.CLOTUREE)).thenReturn(true);
        when(users.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> service.updateUser(adminActor, adminId, new UserUpdateRequest(null, null, null, false)))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.SELF_DEMOTION);

        assertThatThrownBy(() -> service.updateUser(adminActor, otherAdminId, new UserUpdateRequest(null, null, null, false)))
            .isInstanceOf(BusinessException.class)
            .hasMessage(UserService.LAST_ADMIN_PROTECTED);

        assertThatThrownBy(() -> service.updateUser(adminActor, teacherId, new UserUpdateRequest(null, null, null, false)))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.TEACHER_STILL_NEEDED);

        UserView patched = service.updateUser(adminActor, otherAdminId, new UserUpdateRequest("Admin Renomme", null, null, null));
        assertThat(patched.name()).isEqualTo("Admin Renomme");
        assertThat(patched.email()).isEqualTo("admin2@agil.local");
        assertThat(patched.role()).isEqualTo(Role.ADMIN);
        assertThat(patched.active()).isTrue();
    }

    private UserAccount user(UUID id, String name, String email, Role role, boolean active) {
        UserAccount account = new UserAccount(name, email, passwordEncoder.encode("secret123"), role);
        account.setActive(active);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }
}
