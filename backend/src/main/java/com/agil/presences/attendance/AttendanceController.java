package com.agil.presences.attendance;

import com.agil.presences.attendance.AttendanceDtos.AttendanceSaveRequest;
import com.agil.presences.attendance.AttendanceDtos.AttendanceSheetView;
import com.agil.presences.common.security.Actor;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/sessions/{id}/attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @GetMapping
    public AttendanceSheetView get(Actor actor, @PathVariable("id") UUID sessionId) {
        return attendanceService.getSheet(actor, sessionId);
    }

    @PutMapping
    public AttendanceSheetView save(
            Actor actor,
            @PathVariable("id") UUID sessionId,
            @Valid @RequestBody AttendanceSaveRequest request) {
        return attendanceService.saveSheet(actor, sessionId, request);
    }
}
