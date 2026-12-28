package com.triageflow.ticket_service.controller;

import com.triageflow.ticket_service.domain.Role;
import com.triageflow.ticket_service.domain.User;
import com.triageflow.ticket_service.dto.AuthDtos.*;
import com.triageflow.ticket_service.repository.UserRepository;
import com.triageflow.ticket_service.security.JwtService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthController(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        if (userRepository.existsByEmailIgnoreCase(req.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        User user = new User(
                req.email().trim().toLowerCase(),
                passwordEncoder.encode(req.password()),
                req.fullName().trim(),
                Role.AGENT
        );
        User saved = userRepository.save(user);
        return new AuthResponse(jwtService.generateToken(saved), "Bearer", saved.getEmail(), saved.getRole().name());
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        User user = userRepository.findByEmailIgnoreCase(req.email().trim())
                .filter(User::isActive)
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));

        return new AuthResponse(jwtService.generateToken(user), "Bearer", user.getEmail(), user.getRole().name());
    }
}