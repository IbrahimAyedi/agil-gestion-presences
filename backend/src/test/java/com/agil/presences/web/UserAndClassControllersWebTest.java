package com.agil.presences.web;

import com.agil.presences.access.AccessPolicy;
import com.agil.presences.classgroup.ClassGroup;
import com.agil.presences.classgroup.ClassGroupController;
import com.agil.presences.classgroup.ClassGroupRepository;
import com.agil.presences.classgroup.ClassGroupService;
import com.agil.presences.common.security.ActiveUserSessionFilter;
import com.agil.presences.common.security.AuthenticatedUser;
import com.agil.presences.common.web.GlobalExceptionHandler;
import com.agil.presences.config.CorsProperties;
import com.agil.presences.config.SecurityConfig;
import com.agil.presences.config.WebMvcConfig;
import com.agil.presences.enrollment.EnrollmentRepository;
import com.agil.presences.session.ClassSessionRepository;
import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import com.agil.presences.user.UserAccountRepository;
import com.agil.presences.user.UserController;
import com.agil.presences.user.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({UserController.class, ClassGroupController.class})
@ActiveProfiles("test")
@Import({
    SecurityConfig.class,
    WebMvcConfig.class,
    GlobalExceptionHandler.class,
    ActiveUserSessionFilter.class,
    AccessPolicy.class,
    UserService.class,
    ClassGroupService.class,
    UserAndClassControllersWebTest.TestSupportConfig.class
})
class UserAndClassControllersWebTest {

    @TestConfiguration
    @EnableConfigurationProperties(CorsProperties.class)
    static class TestSupportConfig {
        @Bean
        PasswordEncoder passwordEncoder() {
            return PasswordEncoderFactories.createDelegatingPasswordEncoder();
        }

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserAccountRepository users;

    @MockitoBean
    private ClassGroupRepository classes;

    @MockitoBean
    private EnrollmentRepository enrollments;

    @MockitoBean
    private ClassSessionRepository sessions;

    @Test
    void usersEndpointsEnforceAuthAndRoleAndReturnCreatedUserWithNoStore() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        UUID respId = UUID.randomUUID();
        UserAccount admin = user(adminId, "Admin", "admin@agil.local", Role.ADMIN, true);
        UserAccount teacher = user(teacherId, "Prof", "prof@agil.local", Role.ENSEIGNANT, true);
        UserAccount resp = user(respId, "Resp", "resp@agil.local", Role.RESPONSABLE, true);

        when(users.findById(adminId)).thenReturn(Optional.of(admin));
        when(users.findById(teacherId)).thenReturn(Optional.of(teacher));
        when(users.findById(respId)).thenReturn(Optional.of(resp));
        when(users.findAllByOrderByNameAsc()).thenReturn(List.of(admin, teacher));
        when(users.existsByEmailIgnoreCase("nouveau@agil.local")).thenReturn(false);
        when(users.save(any(UserAccount.class))).thenAnswer(inv -> {
            UserAccount saved = inv.getArgument(0);
            if (saved.getId() == null) {
                ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            }
            return saved;
        });

        mockMvc.perform(get("/users"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/users").with(actorAuth(teacherId, Role.ENSEIGNANT)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/users").with(actorAuth(respId, Role.RESPONSABLE)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/users").with(actorAuth(adminId, Role.ADMIN)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].email").value("admin@agil.local"))
            .andExpect(jsonPath("$[0].passwordHash").doesNotExist());

        mockMvc.perform(post("/users")
                .with(actorAuth(adminId, Role.ADMIN))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"A\",\"email\":\"bad\",\"role\":\"ENSEIGNANT\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fields.name").isNotEmpty())
            .andExpect(jsonPath("$.fields.email").isNotEmpty());

        mockMvc.perform(post("/users")
                .with(actorAuth(adminId, Role.ADMIN))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Nouveau Prof\",\"email\":\"nouveau@agil.local\",\"role\":\"ENSEIGNANT\"}"))
            .andExpect(status().isCreated())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.temporaryPassword").isNotEmpty())
            .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mockMvc.perform(patch("/users/" + teacherId)
                .with(actorAuth(adminId, Role.ADMIN))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Prof Modifie\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Prof Modifie"))
            .andExpect(jsonPath("$.role").value("ENSEIGNANT"));
    }

    @Test
    void classesEndpointsEnforceScopeAndValidationAndDtos() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        UUID respId = UUID.randomUUID();
        UUID classId = UUID.randomUUID();
        UserAccount admin = user(adminId, "Admin", "admin@agil.local", Role.ADMIN, true);
        UserAccount teacher = user(teacherId, "Prof", "prof@agil.local", Role.ENSEIGNANT, true);
        UserAccount resp = user(respId, "Resp", "resp@agil.local", Role.RESPONSABLE, true);

        ClassGroup unassigned = new ClassGroup("L3 IA", "L3", "Informatique");
        ReflectionTestUtils.setField(unassigned, "id", classId);

        when(users.findById(adminId)).thenReturn(Optional.of(admin));
        when(users.findById(teacherId)).thenReturn(Optional.of(teacher));
        when(users.findById(respId)).thenReturn(Optional.of(resp));
        when(users.findByIdInAndRoleAndActiveTrue(List.of(teacherId), Role.ENSEIGNANT)).thenReturn(List.of(teacher));

        when(classes.findAllByOrderByNameAsc()).thenReturn(List.of(unassigned));
        when(classes.findAssignedTo(teacherId)).thenReturn(List.of());
        when(classes.findById(classId)).thenReturn(Optional.of(unassigned));
        when(classes.findByIdForUpdate(classId)).thenReturn(Optional.of(unassigned));
        when(classes.save(any(ClassGroup.class))).thenAnswer(inv -> {
            ClassGroup saved = inv.getArgument(0);
            if (saved.getId() == null) {
                ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            }
            return saved;
        });
        when(enrollments.countActiveStudents(any(), any())).thenReturn(List.of());
        when(enrollments.findByClassIdWithStudent(classId)).thenReturn(List.of());
        when(sessions.findByClassIdWithDetails(classId)).thenReturn(List.of());

        mockMvc.perform(get("/classes"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/classes").with(actorAuth(respId, Role.RESPONSABLE)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/classes").with(actorAuth(adminId, Role.ADMIN)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].name").value("L3 IA"));

        mockMvc.perform(get("/classes/" + classId).with(actorAuth(teacherId, Role.ENSEIGNANT)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/classes/" + classId).with(actorAuth(adminId, Role.ADMIN)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.group.id").value(classId.toString()))
            .andExpect(jsonPath("$.enrollments").isArray())
            .andExpect(jsonPath("$.sessions").isArray());

        mockMvc.perform(post("/classes")
                .with(actorAuth(teacherId, Role.ENSEIGNANT))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"L3 GL\",\"level\":\"L3\",\"program\":\"Info\"}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/classes")
                .with(actorAuth(adminId, Role.ADMIN))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"L3 GL\",\"level\":\"L3\",\"program\":\"Info\",\"teacherIds\":[\"" + teacherId + "\"]}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("L3 GL"))
            .andExpect(jsonPath("$.teacherIds[0]").value(teacherId.toString()));

        mockMvc.perform(patch("/classes/" + classId)
                .with(actorAuth(adminId, Role.ADMIN))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"archived\":true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.archived").value(true));
    }

    private RequestPostProcessor actorAuth(UUID id, Role role) {
        AuthenticatedUser principal = new AuthenticatedUser(id, role);
        return authentication(new UsernamePasswordAuthenticationToken(
            principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))));
    }

    private UserAccount user(UUID id, String name, String email, Role role, boolean active) {
        UserAccount account = new UserAccount(name, email, "{bcrypt}hash", role);
        account.setActive(active);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }
}
