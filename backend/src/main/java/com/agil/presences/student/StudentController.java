package com.agil.presences.student;

import com.agil.presences.common.security.Actor;
import com.agil.presences.student.StudentDtos.StudentCreateRequest;
import com.agil.presences.student.StudentDtos.StudentUpdateRequest;
import com.agil.presences.student.StudentDtos.StudentView;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/students")
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    public List<StudentView> list(Actor actor) {
        return studentService.listStudents(actor);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StudentView create(Actor actor, @Valid @RequestBody StudentCreateRequest request) {
        return studentService.createStudent(actor, request);
    }

    @PatchMapping("/{id}")
    public StudentView update(
            Actor actor,
            @PathVariable UUID id,
            @Valid @RequestBody StudentUpdateRequest request) {
        return studentService.updateStudent(actor, id, request);
    }
}
