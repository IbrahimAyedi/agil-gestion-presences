package com.agil.presences.auth;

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
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
    RealCsrfFlowWebTest.TestSupportConfig.class
})
class RealCsrfFlowWebTest {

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
    void realCsrfCookieAndHeaderFlowWorksWithoutMockMvcHelper() throws Exception {
        UUID userId = UUID.randomUUID();
        UserAccount admin = new UserAccount("Admin", "admin@agil.local", passwordEncoder.encode("Secret123!"), Role.ADMIN);
        ReflectionTestUtils.setField(admin, "id", userId);
        when(users.findByEmailIgnoreCase("admin@agil.local")).thenReturn(Optional.of(admin));
        when(users.findById(userId)).thenReturn(Optional.of(admin));

        MvcResult csrfResult = mockMvc.perform(get("/auth/csrf"))
            .andExpect(status().isOk())
            .andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();

        mockMvc.perform(post("/auth/login")
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@agil.local\",\"password\":\"Secret123!\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(userId.toString()));
    }
}
