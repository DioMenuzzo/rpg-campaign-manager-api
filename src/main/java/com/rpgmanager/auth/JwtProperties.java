package com.rpgmanager.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Configuração dos tokens: {@code rpg.security.jwt.secret} (RPG_JWT_SECRET) e {@code rpg.security.jwt.ttl}.
 * Sem um segredo de pelo menos 32 bytes a aplicação nem sobe, para não rodar em produção com chave fraca.
 */
@ConfigurationProperties("rpg.security.jwt")
public record JwtProperties(String secret, Duration ttl) {

    static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "Defina a variável de ambiente RPG_JWT_SECRET com pelo menos %d caracteres "
                            .formatted(MIN_SECRET_BYTES)
                            + "(sugestão: openssl rand -base64 48)");
        }
        if (ttl == null) {
            ttl = Duration.ofDays(7);
        }
    }

    public byte[] secretBytes() {
        return secret.getBytes(StandardCharsets.UTF_8);
    }
}
