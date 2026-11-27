package com.agil.presences;

import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import com.agil.presences.user.UserAccountRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Scénario d'intégration applicative complet (23 opérations REST métier + GET /auth/csrf)
 * sur PostgreSQL réel (Testcontainers + Flyway V1 + Spring Security + CSRF réel).
 */
@IntegrationTest
class BackendEndToEndIT {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserAccountRepository users;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("TRUNCATE TABLE attendance_records, session_roster, class_sessions, enrollments, students, class_teachers, classes, users CASCADE");
    }

    @Test
    void fullBusinessScenarioAndAll23OperationsWorkEndToEnd() throws Exception {
        // 1. Initialisation contrôlée d'un administrateur de test
        users.save(new UserAccount("Admin Test", "admin@agil.local", passwordEncoder.encode("AdminPass123!"), Role.ADMIN));

        // 2. Authentification ADMIN avec CSRF réel (cookie XSRF-TOKEN + en-tête X-XSRF-TOKEN)
        SessionContext adminCtx = login("admin@agil.local", "AdminPass123!");
        mvc.perform(get("/auth/session").session(adminCtx.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("ADMIN"));

        // 3. Création d'un enseignant
        MvcResult teacherCreateRes = mvc.perform(post("/users")
                .session(adminCtx.session())
                .cookie(adminCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", adminCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Prof Un\",\"email\":\"prof@agil.local\",\"role\":\"ENSEIGNANT\"}"))
            .andExpect(status().isCreated())
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.temporaryPassword").isNotEmpty())
            .andReturn();
        JsonNode teacherJson = mapper.readTree(teacherCreateRes.getResponse().getContentAsString());
        String teacherId = teacherJson.get("id").asText();
        String teacherTempPass = teacherJson.get("temporaryPassword").asText();

        // 4. Création d'un responsable
        MvcResult respCreateRes = mvc.perform(post("/users")
                .session(adminCtx.session())
                .cookie(adminCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", adminCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Resp Un\",\"email\":\"resp@agil.local\",\"role\":\"RESPONSABLE\"}"))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode respJson = mapper.readTree(respCreateRes.getResponse().getContentAsString());
        String respTempPass = respJson.get("temporaryPassword").asText();

        mvc.perform(get("/users").session(adminCtx.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(3));

        // 5-6. Création d'une classe et affectation de l'enseignant
        MvcResult classRes = mvc.perform(post("/classes")
                .session(adminCtx.session())
                .cookie(adminCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", adminCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"L3 Info\",\"level\":\"L3\",\"program\":\"Informatique\",\"teacherIds\":[\"" + teacherId + "\"]}"))
            .andExpect(status().isCreated())
            .andReturn();
        String classId = mapper.readTree(classRes.getResponse().getContentAsString()).get("id").asText();

        mvc.perform(patch("/classes/" + classId)
                .session(adminCtx.session())
                .cookie(adminCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", adminCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"program\":\"Génie Logiciel\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.program").value("Génie Logiciel"));

        // 7. Création de plusieurs étudiants
        String s1Id = createStudent(adminCtx, "ETU-001", "Alice", "Martin");
        String s2Id = createStudent(adminCtx, "ETU-002", "Bob", "Dupont");
        mvc.perform(get("/students").session(adminCtx.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(patch("/students/" + s2Id)
                .session(adminCtx.session())
                .cookie(adminCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", adminCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"lastName\":\"Durand\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lastName").value("Durand"));

        // 8. Inscription des étudiants
        String e1Id = enrollStudent(adminCtx, classId, s1Id, "2026-09-01");
        enrollStudent(adminCtx, classId, s2Id, "2026-09-01");

        // 9. Authentification ENSEIGNANT + changement de mot de passe
        SessionContext teacherCtx = login("prof@agil.local", teacherTempPass);
        mvc.perform(put("/auth/password")
                .session(teacherCtx.session())
                .cookie(teacherCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", teacherCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"current\":\"" + teacherTempPass + "\",\"next\":\"ProfPass123!\"}"))
            .andExpect(status().isNoContent());

        // Consultation classes côté enseignant
        mvc.perform(get("/classes").session(teacherCtx.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].studentCount").value(2));
        mvc.perform(get("/classes/" + classId).session(teacherCtx.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.enrollments.length()").value(2));

        // 10. Création d'une séance par l'enseignant
        MvcResult sessionRes = mvc.perform(post("/classes/" + classId + "/sessions")
                .session(teacherCtx.session())
                .cookie(teacherCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", teacherCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"subject\":\"Architecture\",\"date\":\"2026-11-27\",\"startsAt\":\"09:00\",\"endsAt\":\"11:00\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PLANIFIEE"))
            .andReturn();
        String sessionId = mapper.readTree(sessionRes.getResponse().getContentAsString()).get("id").asText();

        mvc.perform(get("/sessions/" + sessionId).session(teacherCtx.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.subject").value("Architecture"));

        // 11. Ouverture de la séance
        mvc.perform(post("/sessions/" + sessionId + "/transition")
                .session(teacherCtx.session())
                .cookie(teacherCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", teacherCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"open\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("OUVERTE"));

        // 12. Vérification du roster
        MvcResult sheetRes = mvc.perform(get("/sessions/" + sessionId + "/attendance").session(teacherCtx.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.revision").value(1))
            .andExpect(jsonPath("$.rows.length()").value(2))
            .andReturn();
        int rev1 = mapper.readTree(sheetRes.getResponse().getContentAsString()).get("revision").asInt();

        // 13. Saisie partielle des présences
        MvcResult save1Res = mvc.perform(put("/sessions/" + sessionId + "/attendance")
                .session(teacherCtx.session())
                .cookie(teacherCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", teacherCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"revision\":" + rev1 + ",\"rows\":[{\"studentId\":\"" + s1Id + "\",\"status\":\"PRESENT\"}]}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.revision").value(2))
            .andReturn();
        int rev2 = mapper.readTree(save1Res.getResponse().getContentAsString()).get("revision").asInt();

        // 14. Modification sur feuille encore ouverte (complétion s2 = ABSENT)
        mvc.perform(put("/sessions/" + sessionId + "/attendance")
                .session(teacherCtx.session())
                .cookie(teacherCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", teacherCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"revision\":" + rev2 + ",\"rows\":[{\"studentId\":\"" + s2Id + "\",\"status\":\"ABSENT\"}]}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.revision").value(3));

        // 15. Rejet d'une révision obsolète (409)
        mvc.perform(put("/sessions/" + sessionId + "/attendance")
                .session(teacherCtx.session())
                .cookie(teacherCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", teacherCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"revision\":" + rev1 + ",\"rows\":[{\"studentId\":\"" + s1Id + "\",\"status\":\"RETARD\"}]}"))
            .andExpect(status().isConflict());

        // 16. Clôture de la séance
        mvc.perform(post("/sessions/" + sessionId + "/transition")
                .session(teacherCtx.session())
                .cookie(teacherCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", teacherCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"close\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CLOTUREE"));

        // 17. Refus de modification après clôture
        mvc.perform(put("/sessions/" + sessionId + "/attendance")
                .session(teacherCtx.session())
                .cookie(teacherCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", teacherCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"revision\":4,\"rows\":[{\"studentId\":\"" + s1Id + "\",\"status\":\"ABSENT\"}]}"))
            .andExpect(status().isConflict());

        // Fin d'inscription de s1 (préservation de l'historique)
        mvc.perform(patch("/classes/" + classId + "/enrollments/" + e1Id)
                .session(adminCtx.session())
                .cookie(adminCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", adminCtx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"endedOn\":\"2026-11-30\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.endedOn").value("2026-11-30"));

        // 18-20. Consultation historique & statistiques par RESPONSABLE
        SessionContext respCtx = login("resp@agil.local", respTempPass);
        mvc.perform(get("/students/" + s2Id + "/history").session(respCtx.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.entries.length()").value(1))
            .andExpect(jsonPath("$.totals.absenceRate").value(100.0));

        mvc.perform(get("/statistics").session(respCtx.session()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totals.sessions").value(1))
            .andExpect(jsonPath("$.totals.observations").value(2))
            .andExpect(jsonPath("$.totals.attendanceRate").value(50.0))
            .andExpect(jsonPath("$.alertThreshold").value(20))
            .andExpect(jsonPath("$.students[0].atRisk").value(true));

        // 21. Refus d'accès
        mvc.perform(get("/users").session(respCtx.session())).andExpect(status().isForbidden());
        mvc.perform(get("/classes").session(respCtx.session())).andExpect(status().isForbidden());

        // 22-23. Déconnexion et invalidation de session
        mvc.perform(post("/auth/logout")
                .session(respCtx.session())
                .cookie(respCtx.xsrfCookie())
                .header("X-XSRF-TOKEN", respCtx.xsrfToken()))
            .andExpect(status().isNoContent());

        mvc.perform(get("/auth/session").session(respCtx.session()))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void concurrentLastAdminDeactivationReturnsConflictForOneAndPreservesOneActiveAdmin() throws Exception {
        UserAccount admin1 = users.save(new UserAccount("Admin 1", "a1@agil.local", passwordEncoder.encode("Pass123!"), Role.ADMIN));
        UserAccount admin2 = users.save(new UserAccount("Admin 2", "a2@agil.local", passwordEncoder.encode("Pass123!"), Role.ADMIN));
        UserAccount admin3 = users.save(new UserAccount("Admin 3", "a3@agil.local", passwordEncoder.encode("Pass123!"), Role.ADMIN));

        // Désactive admin3 pour ne laisser que 2 ADMIN actifs (admin1 et admin2)
        SessionContext ctx3 = login("a3@agil.local", "Pass123!");
        SessionContext ctx1 = login("a1@agil.local", "Pass123!");
        mvc.perform(patch("/users/" + admin3.getId())
                .session(ctx1.session())
                .cookie(ctx1.xsrfCookie())
                .header("X-XSRF-TOKEN", ctx1.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}"))
            .andExpect(status().isOk());

        SessionContext ctx2 = login("a2@agil.local", "Pass123!");

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> deactivate1 = () -> {
                ready.countDown();
                start.await();
                return mvc.perform(patch("/users/" + admin1.getId())
                        .session(ctx2.session())
                        .cookie(ctx2.xsrfCookie())
                        .header("X-XSRF-TOKEN", ctx2.xsrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                    .andReturn().getResponse().getStatus();
            };
            Callable<Integer> deactivate2 = () -> {
                ready.countDown();
                start.await();
                return mvc.perform(patch("/users/" + admin2.getId())
                        .session(ctx1.session())
                        .cookie(ctx1.xsrfCookie())
                        .header("X-XSRF-TOKEN", ctx1.xsrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                    .andReturn().getResponse().getStatus();
            };

            Future<Integer> f1 = pool.submit(deactivate1);
            Future<Integer> f2 = pool.submit(deactivate2);
            ready.await();
            start.countDown();

            int s1 = f1.get();
            int s2 = f2.get();
            assertThat(List.of(s1, s2)).containsExactlyInAnyOrder(200, 409);
            assertThat(users.countByRoleAndActiveTrue(Role.ADMIN)).isEqualTo(1L);
        } finally {
            pool.shutdownNow();
        }
    }

    private SessionContext login(String email, String password) throws Exception {
        MvcResult csrfRes = mvc.perform(get("/auth/csrf")).andExpect(status().isOk()).andReturn();
        Cookie xsrfCookie = csrfRes.getResponse().getCookie("XSRF-TOKEN");
        MvcResult loginRes = mvc.perform(post("/auth/login")
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
            .andExpect(status().isOk())
            .andReturn();
        MockHttpSession session = (MockHttpSession) loginRes.getRequest().getSession(false);
        Cookie updatedXsrf = loginRes.getResponse().getCookie("XSRF-TOKEN");
        Cookie activeXsrf = updatedXsrf != null ? updatedXsrf : xsrfCookie;
        return new SessionContext(session, activeXsrf, activeXsrf.getValue());
    }

    private String createStudent(SessionContext ctx, String reg, String first, String last) throws Exception {
        MvcResult res = mvc.perform(post("/students")
                .session(ctx.session())
                .cookie(ctx.xsrfCookie())
                .header("X-XSRF-TOKEN", ctx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"registration\":\"" + reg + "\",\"firstName\":\"" + first + "\",\"lastName\":\"" + last + "\",\"email\":\"\"}"))
            .andExpect(status().isCreated())
            .andReturn();
        return mapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    private String enrollStudent(SessionContext ctx, String classId, String studentId, String enrolledOn) throws Exception {
        MvcResult res = mvc.perform(post("/classes/" + classId + "/enrollments")
                .session(ctx.session())
                .cookie(ctx.xsrfCookie())
                .header("X-XSRF-TOKEN", ctx.xsrfToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studentId\":\"" + studentId + "\",\"enrolledOn\":\"" + enrolledOn + "\"}"))
            .andExpect(status().isCreated())
            .andReturn();
        return mapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    private record SessionContext(MockHttpSession session, Cookie xsrfCookie, String xsrfToken) {
    }
}
