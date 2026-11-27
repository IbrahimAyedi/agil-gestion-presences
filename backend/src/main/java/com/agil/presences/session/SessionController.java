package com.agil.presences.session;

import com.agil.presences.common.security.Actor;
import com.agil.presences.session.SessionDtos.SessionCreateRequest;
import com.agil.presences.session.SessionDtos.SessionView;
import com.agil.presences.session.SessionDtos.TransitionRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class SessionController {

    private final SessionService sessionService;

    public SessionController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @PostMapping("/classes/{id}/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionView create(
            Actor actor,
            @PathVariable("id") UUID classId,
            @Valid @RequestBody SessionCreateRequest request) {
        return sessionService.createSession(actor, classId, request);
    }

    @GetMapping("/sessions/{id}")
    public SessionView detail(Actor actor, @PathVariable UUID id) {
        return sessionService.getSession(actor, id);
    }

    @PostMapping("/sessions/{id}/transition")
    public SessionView transition(
            Actor actor,
            @PathVariable UUID id,
            @Valid @RequestBody TransitionRequest request) {
        return sessionService.transition(actor, id, request);
    }
}
