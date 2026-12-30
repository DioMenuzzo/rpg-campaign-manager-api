package com.rpgmanager.auth;

import com.rpgmanager.auth.dto.AuthResponse;
import com.rpgmanager.auth.dto.LoginRequest;
import com.rpgmanager.auth.dto.RegisterRequest;
import com.rpgmanager.auth.dto.UserResponse;
import com.rpgmanager.common.exception.BusinessConflictException;
import com.rpgmanager.common.exception.InvalidCredentialsException;
import com.rpgmanager.common.exception.ResourceNotFoundException;
import com.rpgmanager.user.AppUser;
import com.rpgmanager.user.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;
    private final CurrentUser currentUser;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokens,
                       CurrentUser currentUser) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.currentUser = currentUser;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = AppUser.normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw new BusinessConflictException("Já existe uma conta com este e-mail");
        }
        AppUser user = users.saveAndFlush(
                new AppUser(email, request.displayName(), passwordEncoder.encode(request.password())));
        return authResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        AppUser user = users.findByEmail(AppUser.normalizeEmail(request.email()))
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(InvalidCredentialsException::new);
        return authResponse(user);
    }

    public UserResponse me() {
        Long id = currentUser.id();
        return users.findById(id)
                .map(UserResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário", id));
    }

    private AuthResponse authResponse(AppUser user) {
        TokenService.IssuedToken token = tokens.issue(user);
        return new AuthResponse(token.value(), "Bearer", token.expiresInSeconds(), UserResponse.from(user));
    }
}
