package com.example.UserService.controller;

import com.example.UserService.request.UserRequest;
import com.example.UserService.request.UserUpdateRequest;
import com.example.UserService.response.UserResponse;
import com.example.UserService.service.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@Validated
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService service;

    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody UserRequest req) {
        log.info("Creating user email={}", req.getEmail());
        UserResponse created = service.create(req);
        log.info("Created user id={} email={}", created.getId(), created.getEmail());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<UserResponse>> getAll() {
        log.info("Fetching all users");
        List<UserResponse> users = service.getAll();
        log.info("Fetched users count={}", users.size());
        return ResponseEntity.ok(users);
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getById(
            @PathVariable @Positive(message = "User id must be greater than 0") Long id) {
        log.info("Fetching user id={}", id);
        return ResponseEntity.ok(service.getById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UserResponse> update(
            @PathVariable @Positive(message = "User id must be greater than 0") Long id,
            @Valid @RequestBody UserUpdateRequest req) {
        log.info("Updating user id={} email={}", id, req.getEmail());
        UserResponse updated = service.update(id, req);
        log.info("Updated user id={} email={}", updated.getId(), updated.getEmail());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable @Positive(message = "User id must be greater than 0") Long id) {
        log.info("Deleting user id={}", id);
        service.delete(id);
        log.info("Deleted user id={}", id);
        return ResponseEntity.noContent().build();
    }
}
