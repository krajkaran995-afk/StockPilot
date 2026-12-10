package com.stockpilot.user;

import com.stockpilot.audit.AuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("@rbac.canManageUsers(authentication)")
public class UserController {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;
    public UserController(UserRepository users, PasswordEncoder passwordEncoder, AuditService audit) {
        this.users = users; this.passwordEncoder = passwordEncoder; this.audit = audit;
    }

    @GetMapping
    Page<UserResponse> find(Pageable pageable) {
        return users.findAll(pageable).map(UserResponse::from);
    }

    @PostMapping
    UserResponse create(@Valid @RequestBody UserRequest request, Authentication auth) {
        if (users.existsByEmailIgnoreCase(request.email())) throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with this email already exists.");
        UserEntity user = users.save(new UserEntity(request.name().trim(), request.email().toLowerCase(Locale.ROOT),
                passwordEncoder.encode(request.password()), request.role()));
        users.findByEmailIgnoreCase(auth.getName()).ifPresent(actor ->
                audit.record(actor, "USER_CREATED", "User", user.getId(), "User created with role " + request.role().name() + "."));
        return UserResponse.from(user);
    }

    @GetMapping("/{id}")
    UserResponse findById(@PathVariable Long id) {
        return UserResponse.from(users.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found.")));
    }

    @PutMapping("/{id}")
    UserResponse update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request, Authentication auth) {
        UserEntity user = users.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        user.update(request.name().trim(), request.role());
        users.save(user);
        users.findByEmailIgnoreCase(auth.getName()).ifPresent(actor ->
                audit.record(actor, "USER_UPDATED", "User", user.getId(), "User details or role updated."));
        return UserResponse.from(user);
    }

    @PatchMapping("/{id}/active")
    UserResponse setActive(@PathVariable Long id, @Valid @RequestBody ActiveRequest request,
                           Authentication auth) {
        UserEntity user = users.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (request.active()) user.activate(); else user.deactivate();
        users.save(user);
        users.findByEmailIgnoreCase(auth.getName()).ifPresent(actor ->
                audit.record(actor, request.active() ? "USER_ACTIVATED" : "USER_DEACTIVATED", "User", user.getId(),
                        request.active() ? "User activated." : "User deactivated."));
        return UserResponse.from(user);
    }

    public record UserRequest(@NotBlank @Size(max = 140) String name, @NotBlank @Email @Size(max = 190) String email,
                              @NotBlank @Size(min = 12, max = 72) String password, @NotNull Role role) {}
    public record UpdateUserRequest(@NotBlank @Size(max = 140) String name, @NotNull Role role) {}
    public record ActiveRequest(@NotNull Boolean active) {}
    public record UserResponse(Long id, String name, String email, String role, boolean active,
                               java.time.Instant createdAt) {
        static UserResponse from(UserEntity user) {
            return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole().name(),
                    user.isActive(), user.getCreatedAt());
        }
    }
}
