package com.stockpilot.auth;

import com.stockpilot.audit.AuditService;
import com.stockpilot.security.JwtService;
import com.stockpilot.user.UserEntity;
import com.stockpilot.user.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthenticationManager authenticationManager;
    private final UserRepository users;
    private final JwtService jwtService;
    private final AuditService audit;

    public AuthController(AuthenticationManager authenticationManager, UserRepository users, JwtService jwtService, AuditService audit) {
        this.authenticationManager = authenticationManager;
        this.users = users;
        this.jwtService = jwtService;
        this.audit = audit;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(request.email(), request.password()));
        UserEntity user = users.findByEmailIgnoreCase(request.email())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password."));
        audit.record(user, "LOGIN_SUCCESS", "User", user.getId(), "Successful authentication.");
        return new LoginResponse(jwtService.issue(user),
                new UserSummary(user.getId(), user.getName(), user.getEmail(), user.getRole().name()));
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank @Size(max = 200) String password) {}
    public record LoginResponse(String token, UserSummary user) {}
    public record UserSummary(Long id, String name, String email, String role) {}
}
