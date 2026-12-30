package com.rpgmanager.auth;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Quem está fazendo a requisição atual. O id do usuário vai no "subject" do token.
 * É um bean (e não um método estático) para poder ser simulado nos testes de unidade.
 */
@Component
public class CurrentUser {

    public Long id() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token) {
            return Long.valueOf(token.getName());
        }
        throw new IllegalStateException("Nenhum usuário autenticado nesta requisição");
    }
}
