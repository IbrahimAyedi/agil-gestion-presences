package com.agil.presences.classgroup;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.classgroup.ClassGroupDtos.ClassCreateRequest;
import com.agil.presences.classgroup.ClassGroupDtos.ClassDetailView;
import com.agil.presences.classgroup.ClassGroupDtos.ClassGroupView;
import com.agil.presences.classgroup.ClassGroupDtos.ClassUpdateRequest;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.ErrorType;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.Actor;
import com.agil.presences.enrollment.EnrollmentRepository;
import com.agil.presences.session.ClassSessionRepository;
import com.agil.presences.session.SessionStatus;
import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import com.agil.presences.user.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClassGroupServiceTest {

    private final ClassGroupRepository classes = mock(ClassGroupRepository.class);
    private final EnrollmentRepository enrollments = mock(EnrollmentRepository.class);
    private final ClassSessionRepository sessions = mock(ClassSessionRepository.class);
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final AccessPolicy accessPolicy = new AccessPolicy(classes);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC);
    private final ClassGroupService service = new ClassGroupService(
        classes, enrollments, sessions, users, accessPolicy, clock);

    private final Actor adminActor = new Actor(UUID.randomUUID(), Role.ADMIN);
    private final UUID teacherId = UUID.randomUUID();
    private final Actor teacherActor = new Actor(teacherId, Role.ENSEIGNANT);
    private final Actor responsableActor = new Actor(UUID.randomUUID(), Role.RESPONSABLE);

    @Test
    void listClassesAppliesRoleScopeAndForbidsResponsable() {
        ClassGroup group = classGroup(UUID.randomUUID(), "L3 Info", List.of(teacherId));
        when(classes.findAllByOrderByNameAsc()).thenReturn(List.of(group));
        when(classes.findAssignedTo(teacherId)).thenReturn(List.of(group));
        when(enrollments.countActiveStudents(any(), any())).thenReturn(List.of());

        assertThat(service.listClasses(adminActor)).hasSize(1);
        assertThat(service.listClasses(teacherActor)).hasSize(1);
        assertThatThrownBy(() -> service.listClasses(responsableActor))
            .isInstanceOf(BusinessException.class)
            .extracting(ex -> ((BusinessException) ex).type()).isEqualTo(ErrorType.FORBIDDEN);
    }

    @Test
    void createClassValidatesActiveTeachers() {
        UserAccount activeTeacher = new UserAccount("Prof", "prof@agil.local", "{bcrypt}x", Role.ENSEIGNANT);
        ReflectionTestUtils.setField(activeTeacher, "id", teacherId);

        when(users.findByIdInAndRoleAndActiveTrue(List.of(teacherId), Role.ENSEIGNANT))
            .thenReturn(List.of(activeTeacher));
        when(classes.save(any(ClassGroup.class))).thenAnswer(inv -> {
            ClassGroup saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            return saved;
        });

        ClassGroupView created = service.createClass(
            adminActor,
            new ClassCreateRequest("L3 GL", "L3", "Informatique", List.of(teacherId)));
        assertThat(created.teacherIds()).containsExactly(teacherId);

        UUID invalidTeacherId = UUID.randomUUID();
        when(users.findByIdInAndRoleAndActiveTrue(List.of(invalidTeacherId), Role.ENSEIGNANT))
            .thenReturn(List.of());

        assertThatThrownBy(() -> service.createClass(
            adminActor,
            new ClassCreateRequest("L3 GL", "L3", "Informatique", List.of(invalidTeacherId))))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.TEACHER_UNAVAILABLE)
            .extracting(ex -> ((BusinessException) ex).fields()).satisfies(fields ->
                assertThat(fields).containsEntry("teacherId", Messages.TEACHER_UNAVAILABLE_FIELD));
    }

    @Test
    void getClassDetailEnforcesTeacherAssignment() {
        UUID classId = UUID.randomUUID();
        ClassGroup unassigned = classGroup(classId, "L3 IA", List.of());
        when(classes.findById(classId)).thenReturn(Optional.of(unassigned));
        when(enrollments.countActiveStudents(any(), any())).thenReturn(List.of());
        when(enrollments.findByClassIdWithStudent(classId)).thenReturn(List.of());
        when(sessions.findByClassIdWithDetails(classId)).thenReturn(List.of());

        ClassDetailView adminDetail = service.getClassDetail(adminActor, classId);
        assertThat(adminDetail.group().name()).isEqualTo("L3 IA");

        assertThatThrownBy(() -> service.getClassDetail(teacherActor, classId))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.CLASS_FORBIDDEN)
            .extracting(ex -> ((BusinessException) ex).type()).isEqualTo(ErrorType.FORBIDDEN);
    }

    @Test
    void updateClassBlocksIncompatibleTeacherRemovalAndArchivingWithActiveSessions() {
        UUID classId = UUID.randomUUID();
        ClassGroup group = classGroup(classId, "L3 GL", List.of(teacherId));
        when(classes.findByIdForUpdate(classId)).thenReturn(Optional.of(group));
        when(sessions.findTeacherIdsOfSessionsNotIn(classId, SessionStatus.CLOTUREE))
            .thenReturn(List.of(teacherId));

        assertThatThrownBy(() -> service.updateClass(
            adminActor, classId, new ClassUpdateRequest(null, null, null, List.of(), null)))
            .isInstanceOf(BusinessException.class)
            .hasMessage(Messages.TEACHER_SCOPE_CONFLICT);

        assertThatThrownBy(() -> service.updateClass(
            adminActor, classId, new ClassUpdateRequest(null, null, null, null, true)))
            .isInstanceOf(BusinessException.class)
            .hasMessage(ClassGroupService.ARCHIVE_WITH_ACTIVE_SESSIONS);
    }

    private ClassGroup classGroup(UUID id, String name, List<UUID> teacherIds) {
        ClassGroup group = new ClassGroup(name, "L3", "Informatique");
        group.replaceTeachers(teacherIds);
        ReflectionTestUtils.setField(group, "id", id);
        return group;
    }
}
