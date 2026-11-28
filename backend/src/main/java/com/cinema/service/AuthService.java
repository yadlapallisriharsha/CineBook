package com.cinema.service;

import com.cinema.dto.Dtos.*;
import com.cinema.exception.ApiException;
import com.cinema.model.Role;
import com.cinema.model.User;
import com.cinema.repository.UserRepository;
import com.cinema.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public static UserResponse toResponse(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole());
    }

    public AuthResponse signup(SignupRequest r) {
        String email = r.email().trim().toLowerCase();
        if (users.existsByEmail(email)) throw ApiException.conflict("Email is already registered");
        User u = new User();
        u.setName(r.name().trim());
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(r.password()));
        u.setRole(Role.USER);                       // sign-up can never create an admin
        users.save(u);
        return new AuthResponse(jwt.generate(u), toResponse(u));
    }

    public AuthResponse login(LoginRequest r) {
        User u = users.findByEmail(r.email().trim().toLowerCase())
                .filter(x -> encoder.matches(r.password(), x.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
        return new AuthResponse(jwt.generate(u), toResponse(u));
    }

    // ---- admin user management
    public List<UserResponse> listUsers() {
        return users.findAll().stream().map(AuthService::toResponse).toList();
    }

    public UserResponse promote(Long id) {
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
        u.setRole(Role.ADMIN);
        return toResponse(users.save(u));
    }
}
