package com.agil.presences.web;

import com.agil.presences.attendance.AttendanceController;
import com.agil.presences.attendance.AttendanceDtos.AttendanceRowView;
import com.agil.presences.attendance.AttendanceDtos.AttendanceSheetView;
import com.agil.presences.attendance.AttendanceService;
import com.agil.presences.attendance.AttendanceStatus;
import com.agil.presences.classgroup.ClassGroupDtos.ClassRef;
import com.agil.presences.common.error.BusinessException;
import com.agil.presences.common.error.Messages;
import com.agil.presences.common.security.ActiveUserSessionFilter;
import com.agil.presences.common.security.AuthenticatedUser;
import com.agil.presences.common.web.GlobalExceptionHandler;
import com.agil.presences.config.CorsProperties;
import com.agil.presences.config.SecurityConfig;
import com.agil.presences.config.WebMvcConfig;
import com.agil.presences.enrollment.EnrollmentController;
import com.agil.presences.enrollment.EnrollmentDtos.EnrollmentView;
import com.agil.presences.enrollment.EnrollmentService;
import com.agil.presences.session.SessionController;
import com.agil.presences.session.SessionDtos.SessionView;
import com.agil.presences.session.SessionService;
import com.agil.presences.session.SessionStatus;
import com.agil.presences.statistics.AttendanceCounts;
import com.agil.presences.statistics.StatisticsController;
import com.agil.presences.statistics.StatisticsDtos.ClassStatistic;
import com.agil.presences.statistics.StatisticsDtos.StatisticsView;
import com.agil.presences.statistics.StatisticsDtos.StudentHistoryView;
import com.agil.presences.statistics.StatisticsService;
import com.agil.presences.student.StudentController;
import com.agil.presences.student.StudentDtos.StudentSummary;
import com.agil.presences.student.StudentDtos.StudentView;
import com.agil.presences.student.StudentService;
import com.agil.presences.user.Role;
import com.agil.presences.user.UserAccount;
import com.agil.presences.user.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({
    StudentController.class,
    EnrollmentController.class,
    SessionController.class,
    AttendanceController.class,
    StatisticsController.class
})
@ActiveProfiles("test")
@Import({
    SecurityConfig.class,
    WebMvcConfig.class,
    GlobalExceptionHandler.class,
    ActiveUserSessionFilter.class,
    Phase2ControllersWebTest.TestSupportConfig.class
})
class Phase2ControllersWebTest {

    @TestConfiguration
    @EnableConfigurationProperties(CorsProperties.class)
    static class TestSupportConfig {
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean private StudentService studentService;
    @MockitoBean private EnrollmentService enrollmentService;
    @MockitoBean private SessionService sessionService;
    @MockitoBean private AttendanceService attendanceService;
    @MockitoBean private StatisticsService statisticsService;
    @MockitoBean private UserAccountRepository users;

    @Test
    void studentsAndEnrollmentsEndpointsValidateJsonAndRoles() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID classId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID enrollmentId = UUID.randomUUID();

        mockMvc.perform(get("/students")).andExpect(status().isUnauthorized());

        when(studentService.listStudents(any())).thenReturn(List.of(
            new StudentView(studentId, "ETU-1", "Alice", "Martin", "", true)));
        mockMvc.perform(get("/students").with(actor(adminId, Role.ADMIN)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].registration").value("ETU-1"));

        when(studentService.createStudent(any(), any())).thenReturn(
            new StudentView(studentId, "ETU-1", "Alice", "Martin", "", true));
        mockMvc.perform(post("/students")
                .with(actor(adminId, Role.ADMIN))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"registration\":\"ETU-1\",\"firstName\":\"Alice\",\"lastName\":\"Martin\",\"email\":\"\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(studentId.toString()));

        when(studentService.updateStudent(any(), eq(studentId), any())).thenReturn(
            new StudentView(studentId, "ETU-1", "Alice", "Martin", "", false));
        mockMvc.perform(patch("/students/" + studentId)
                .with(actor(adminId, Role.ADMIN))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(false));

        when(enrollmentService.enroll(any(), eq(classId), any())).thenReturn(
            new EnrollmentView(enrollmentId, classId,
                new StudentSummary(studentId, "ETU-1", "Alice", "Martin"),
                LocalDate.of(2026, 9, 1), null));
        mockMvc.perform(post("/classes/" + classId + "/enrollments")
                .with(actor(adminId, Role.ADMIN))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studentId\":\"" + studentId + "\",\"enrolledOn\":\"2026-09-01\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.endedOn").isEmpty());

        when(enrollmentService.endEnrollment(any(), eq(classId), eq(enrollmentId), any())).thenReturn(
            new EnrollmentView(enrollmentId, classId,
                new StudentSummary(studentId, "ETU-1", "Alice", "Martin"),
                LocalDate.of(2026, 9, 1), LocalDate.of(2026, 11, 20)));
        mockMvc.perform(patch("/classes/" + classId + "/enrollments/" + enrollmentId)
                .with(actor(adminId, Role.ADMIN))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"endedOn\":\"2026-11-20\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.endedOn").value("2026-11-20"));
    }

    @Test
    void sessionsAttendanceHistoryAndStatisticsEndpointsSerializeExpectedContracts() throws Exception {
        UUID teacherId = UUID.randomUUID();
        UUID classId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID respId = UUID.randomUUID();

        SessionView sessionView = new SessionView(
            sessionId, classId, "L3 Info", teacherId, "Prof",
            LocalDate.of(2026, 11, 27), LocalTime.of(9, 0), LocalTime.of(11, 0),
            "Java", SessionStatus.OUVERTE);

        when(sessionService.createSession(any(), eq(classId), any())).thenReturn(sessionView);
        mockMvc.perform(post("/classes/" + classId + "/sessions")
                .with(actor(teacherId, Role.ENSEIGNANT))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"subject\":\"Java\",\"date\":\"2026-11-27\",\"startsAt\":\"09:00\",\"endsAt\":\"11:00\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.startsAt").value("09:00"))
            .andExpect(jsonPath("$.endsAt").value("11:00"));

        when(sessionService.getSession(any(), eq(sessionId))).thenReturn(sessionView);
        mockMvc.perform(get("/sessions/" + sessionId).with(actor(teacherId, Role.ENSEIGNANT)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("OUVERTE"));

        when(sessionService.transition(any(), eq(sessionId), any())).thenReturn(sessionView);
        mockMvc.perform(post("/sessions/" + sessionId + "/transition")
                .with(actor(teacherId, Role.ENSEIGNANT))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"open\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(sessionId.toString()));

        AttendanceSheetView sheetView = new AttendanceSheetView(2, List.of(
            new AttendanceRowView(new StudentSummary(studentId, "ETU-1", "Alice", "Martin"),
                AttendanceStatus.PRESENT, false, Instant.parse("2026-11-27T09:05:00Z"))));
        when(attendanceService.getSheet(any(), eq(sessionId))).thenReturn(sheetView);
        mockMvc.perform(get("/sessions/" + sessionId + "/attendance").with(actor(teacherId, Role.ENSEIGNANT)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.revision").value(2))
            .andExpect(jsonPath("$.rows[0].status").value("PRESENT"));

        when(attendanceService.saveSheet(any(), eq(sessionId), any()))
            .thenThrow(BusinessException.conflict(Messages.SHEET_CHANGED));
        mockMvc.perform(put("/sessions/" + sessionId + "/attendance")
                .with(actor(teacherId, Role.ENSEIGNANT))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"revision\":1,\"rows\":[{\"studentId\":\"" + studentId + "\",\"status\":\"PRESENT\"}]}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value(Messages.SHEET_CHANGED));

        when(statisticsService.getStudentHistory(any(), eq(studentId), eq(classId))).thenReturn(
            new StudentHistoryView(new StudentSummary(studentId, "ETU-1", "Alice", "Martin"),
                List.of(), AttendanceCounts.EMPTY));
        mockMvc.perform(get("/students/" + studentId + "/history?classId=" + classId)
                .with(actor(respId, Role.RESPONSABLE)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totals.sessions").value(0));

        AttendanceCounts counts = AttendanceCounts.of(1, 2, 2, 0, 0, 0);
        when(statisticsService.getStatistics(any(), eq(null))).thenReturn(
            new StatisticsView(counts, List.of(new ClassRef(classId, "L3 Info")),
                List.of(new ClassStatistic(classId, "L3 Info", counts)),
                List.of(), List.of(sessionView), 20));
        mockMvc.perform(get("/statistics").with(actor(respId, Role.RESPONSABLE)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totals.attendanceRate").value(100.0))
            .andExpect(jsonPath("$.classes[0].id").value(classId.toString()))
            .andExpect(jsonPath("$.classes[0].attendanceRate").value(100.0))
            .andExpect(jsonPath("$.alertThreshold").value(20));
    }

    private RequestPostProcessor actor(UUID id, Role role) {
        UserAccount account = new UserAccount("User", role.name().toLowerCase() + "@agil.local", "hash", role);
        ReflectionTestUtils.setField(account, "id", id);
        when(users.findById(id)).thenReturn(Optional.of(account));
        AuthenticatedUser principal = new AuthenticatedUser(id, role);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
            principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + role.name())));
        return SecurityMockMvcRequestPostProcessors.authentication(auth);
    }
}
