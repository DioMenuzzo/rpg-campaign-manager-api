package com.rpgmanager.auth.dto;

/** Resposta de cadastro e login. O front guarda {@code accessToken} e manda em toda requisição. */
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        UserResponse user
) {
}
