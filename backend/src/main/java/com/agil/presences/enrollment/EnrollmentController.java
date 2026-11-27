package com.agil.presences.enrollment;

import com.agil.presences.common.security.Actor;
import com.agil.presences.enrollment.EnrollmentDtos.EnrollmentCreateRequest;
import com.agil.presences.enrollment.EnrollmentDtos.EnrollmentEndRequest;
import com.agil.presences.enrollment.EnrollmentDtos.EnrollmentView;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/classes/{id}/enrollments")
public class EnrollmentController {

    private final EnrollmentService enrollmentService;

    public EnrollmentController(EnrollmentService enrollmentService) {
        this.enrollmentService = enrollmentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EnrollmentView create(
            Actor actor,
            @PathVariable("id") UUID classId,
            @Valid @RequestBody EnrollmentCreateRequest request) {
        return enrollmentService.enroll(actor, classId, request);
    }

    @PatchMapping("/{enrollmentId}")
    public EnrollmentView end(
            Actor actor,
            @PathVariable("id") UUID classId,
            @PathVariable UUID enrollmentId,
            @Valid @RequestBody EnrollmentEndRequest request) {
        return enrollmentService.endEnrollment(actor, classId, enrollmentId, request);
    }
}
