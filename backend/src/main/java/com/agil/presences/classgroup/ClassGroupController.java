package com.agil.presences.classgroup;

import com.agil.presences.classgroup.ClassGroupDtos.ClassCreateRequest;
import com.agil.presences.classgroup.ClassGroupDtos.ClassDetailView;
import com.agil.presences.classgroup.ClassGroupDtos.ClassGroupView;
import com.agil.presences.classgroup.ClassGroupDtos.ClassUpdateRequest;
import com.agil.presences.common.security.Actor;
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
@RequestMapping("/classes")
public class ClassGroupController {

    private final ClassGroupService classGroupService;

    public ClassGroupController(ClassGroupService classGroupService) {
        this.classGroupService = classGroupService;
    }

    @GetMapping
    public List<ClassGroupView> list(Actor actor) {
        return classGroupService.listClasses(actor);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClassGroupView create(Actor actor, @Valid @RequestBody ClassCreateRequest request) {
        return classGroupService.createClass(actor, request);
    }

    @GetMapping("/{id}")
    public ClassDetailView detail(Actor actor, @PathVariable UUID id) {
        return classGroupService.getClassDetail(actor, id);
    }

    @PatchMapping("/{id}")
    public ClassGroupView update(
            Actor actor,
            @PathVariable UUID id,
            @Valid @RequestBody ClassUpdateRequest request) {
        return classGroupService.updateClass(actor, id, request);
    }
}
