package com.agil.presences.auth;

import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.ActiveUserSessionFilter;
import com.agil.presences.common.web.GlobalExceptionHandler;
import com.agil.presences.config.CorsProperties;
import com.agil.presences.config.SecurityConfig;
import com.agil.presences.config.WebMvcConfig;
import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import com.agil.presences.user.UserAccountRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@ActiveProfiles("test")
@Import({
    SecurityConfig.class,
    WebMvcConfig.class,
    GlobalExceptionHandler.class,
    ActiveUserSessionFilter.class,
    AuthService.class,
    AuthControllerWebTest.TestSupportConfig.class
})
class AuthControllerWebTest {

    @TestConfiguration
    @EnableConfigurationProperties(CorsProperties.class)
    static class TestSupportConfig {
        @Bean
        PasswordEncoder passwordEncoder() {
            return PasswordEncoderFactories.createDelegatingPasswordEncoder();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private UserAccountRepository users;

    @Test
    void csrfEndpointProvidesTokenCookieAndJson() throws Exception {
        mockMvc.perform(get("/auth/csrf"))
            .andExpect(status().isOk())
            .andExpect(cookie().exists("XSRF-TOKEN"))
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"));
    }

    @Test
    void loginRequiresCsrfAndValidatesCredentialsWithoutLeakingPasswordHash() throws Exception {
        UUID userId = UUID.randomUUID();
        UserAccount admin = account(userId, "Admin", "admin@agil.local", "Secret123!", Role.ADMIN, true);
        when(users.findByEmailIgnoreCase("admin@agil.local")).thenReturn(Optional.of(admin));
        when(users.findById(userId)).thenReturn(Optional.of(admin));

        mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@agil.local\",\"password\":\"Secret123!\"}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.message").isNotEmpty());

        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@agil.local\",\"password\":\"Secret123!\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(userId.toString()))
            .andExpect(jsonPath("$.email").value("admin@agil.local"))
            .andExpect(jsonPath("$.role").value("ADMIN"))
            .andExpect(jsonPath("$.passwordHash").doesNotExist())
            .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        mockMvc.perform(get("/auth/session").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(userId.toString()))
            .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void invalidLoginAndDisabledAccountReturnGenericUnauthorized() throws Exception {
        UserAccount disabled = account(UUID.randomUUID(), "Inactif", "off@agil.local", "Secret123!", Role.ENSEIGNANT, false);
        when(users.findByEmailIgnoreCase("off@agil.local")).thenReturn(Optional.of(disabled));
        when(users.findByEmailIgnoreCase("missing@agil.local")).thenReturn(Optional.empty());

        mockMvc.perform(post("/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"off@agil.local\",\"password\":\"Secret123!\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value(AuthService.INVALID_CREDENTIALS));

        mockMvc.perform(post("/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"missing@agil.local\",\"password\":\"Secret123!\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value(AuthService.INVALID_CREDENTIALS));

        mockMvc.perform(get("/auth/session"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutInvalidatesSessionAndPreventsReuse() throws Exception {
        UUID userId = UUID.randomUUID();
        UserAccount teacher = account(userId, "Prof", "prof@agil.local", "Secret123!", Role.ENSEIGNANT, true);
        when(users.findByEmailIgnoreCase("prof@agil.local")).thenReturn(Optional.of(teacher));
        when(users.findById(userId)).thenReturn(Optional.of(teacher));

        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"prof@agil.local\",\"password\":\"Secret123!\"}"))
            .andExpect(status().isOk())
            .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        MvcResult logoutResult = mockMvc.perform(post("/auth/logout")
                .with(csrf())
                .session(session))
            .andExpect(status().isNoContent())
            .andReturn();

        Cookie clearedCookie = logoutResult.getResponse().getCookie("AGIL_SESSION");
        assertThat(clearedCookie).isNotNull();
        assertThat(clearedCookie.getMaxAge()).isZero();
        assertThat(session.isInvalid()).isTrue();

        mockMvc.perform(get("/auth/session").session(session))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void deactivatedAccountSessionIsInvalidatedImmediately() throws Exception {
        UUID userId = UUID.randomUUID();
        UserAccount user = account(userId, "Resp", "resp@agil.local", "Secret123!", Role.RESPONSABLE, true);
        when(users.findByEmailIgnoreCase("resp@agil.local")).thenReturn(Optional.of(user));
        when(users.findById(userId)).thenReturn(Optional.of(user));

        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"resp@agil.local\",\"password\":\"Secret123!\"}"))
            .andExpect(status().isOk())
            .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        user.setActive(false);

        mockMvc.perform(get("/auth/session").session(session))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void changePasswordValidatesCurrentAndUpdatesBcryptHash() throws Exception {
        UUID userId = UUID.randomUUID();
        UserAccount user = account(userId, "Prof", "prof@agil.local", "OldPass123!", Role.ENSEIGNANT, true);
        when(users.findByEmailIgnoreCase("prof@agil.local")).thenReturn(Optional.of(user));
        when(users.findById(userId)).thenReturn(Optional.of(user));

        MvcResult loginResult = mockMvc.perform(post("/auth/login")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"prof@agil.local\",\"password\":\"OldPass123!\"}"))
            .andExpect(status().isOk())
            .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        mockMvc.perform(put("/auth/password")
                .with(csrf())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"current\":\"WrongPass!\",\"next\":\"NewPass123!\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(Messages.WRONG_PASSWORD))
            .andExpect(jsonPath("$.fields.current").value(Messages.WRONG_PASSWORD_FIELD));

        mockMvc.perform(put("/auth/password")
                .with(csrf())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"current\":\"OldPass123!\",\"next\":\"short\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fields.next").isNotEmpty());

        mockMvc.perform(put("/auth/password")
                .with(csrf())
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"current\":\"OldPass123!\",\"next\":\"NewPass123!\"}"))
            .andExpect(status().isNoContent());

        assertThat(passwordEncoder.matches("NewPass123!", user.getPasswordHash())).isTrue();
    }

    @Test
    void corsAllowsConfiguredOriginAndCsrfHeader() throws Exception {
        mockMvc.perform(options("/auth/login")
                .header("Origin", "http://127.0.0.1:5173")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "Content-Type, X-XSRF-TOKEN"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "http://127.0.0.1:5173"))
            .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    private UserAccount account(UUID id, String name, String email, String rawPassword, Role role, boolean active) {
        UserAccount account = new UserAccount(name, email, passwordEncoder.encode(rawPassword), role);
        account.setActive(active);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }
}
