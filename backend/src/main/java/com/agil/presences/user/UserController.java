package com.agil.presences.user;

import com.agil.presences.common.security.Actor;
import com.agil.presences.user.UserDtos.CreatedUserView;
import com.agil.presences.user.UserDtos.UserCreateRequest;
import com.agil.presences.user.UserDtos.UserUpdateRequest;
import com.agil.presences.user.UserDtos.UserView;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<UserView> list(Actor actor) {
        return userService.listUsers(actor);
    }

    @PostMapping
    public ResponseEntity<CreatedUserView> create(Actor actor, @Valid @RequestBody UserCreateRequest request) {
        CreatedUserView created = userService.createUser(actor, request);
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.PRAGMA, "no-cache")
            .body(created);
    }

    @PatchMapping("/{id}")
    public UserView update(
            Actor actor,
            @PathVariable UUID id,
            @Valid @RequestBody UserUpdateRequest request) {
        return userService.updateUser(actor, id, request);
    }
}
