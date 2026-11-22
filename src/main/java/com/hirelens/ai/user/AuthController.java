package com.hirelens.ai.user;

import com.hirelens.ai.security.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.security.Principal;
import java.time.Instant;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final PasswordResetMailService resetMailService;

    public AuthController(AppUserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                          PasswordResetTokenRepository resetTokenRepository, PasswordResetMailService resetMailService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.resetTokenRepository = resetTokenRepository;
        this.resetMailService = resetMailService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new AuthResponse(null, "An account with this email already exists."));
        }
        AppUser user = userRepository.save(new AppUser(
                email,
                passwordEncoder.encode(request.password()),
                request.name().trim(),
                AppUser.AuthProvider.LOCAL));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new AuthResponse(jwtService.generateToken(user), "Account created."));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AppUser user = userRepository.findByEmail(request.email().trim().toLowerCase()).orElse(null);
        if (user == null || user.getPasswordHash() == null
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new AuthResponse(null, "Invalid email or password."));
        }
        return ResponseEntity.ok(new AuthResponse(jwtService.generateToken(user), "Signed in."));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return userRepository.findByEmail(principal.getName())
                .map(user -> ResponseEntity.ok(new UserResponse(user.getId(), user.getName(), user.getEmail())))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<MessageResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        userRepository.findByEmail(request.email().trim().toLowerCase())
                .ifPresent(resetMailService::sendResetLink);
        return ResponseEntity.ok(new MessageResponse(
                "If an account exists for that email, password reset instructions will be sent."));
    }

    @ExceptionHandler(PasswordResetDeliveryException.class)
    public ResponseEntity<MessageResponse> handlePasswordResetDeliveryFailure(
            PasswordResetDeliveryException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new MessageResponse(exception.getMessage()));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<MessageResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        PasswordResetToken resetToken = resetTokenRepository.findByToken(request.token()).orElse(null);
        if (resetToken == null || resetToken.getExpiresAt().isBefore(Instant.now())) {
            if (resetToken != null) {
                resetTokenRepository.delete(resetToken);
            }
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new MessageResponse("This reset link is invalid or has expired."));
        }
        AppUser user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        userRepository.save(user);
        resetTokenRepository.delete(resetToken);
        return ResponseEntity.ok(new MessageResponse("Password updated."));
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 72) String password) {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password) {
    }

    public record ForgotPasswordRequest(@NotBlank @Email String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 8, max = 72) String password) {
    }

    public record AuthResponse(String token, String message) {
    }

    public record UserResponse(Long id, String name, String email) {
    }

    public record MessageResponse(String message) {
    }
}
