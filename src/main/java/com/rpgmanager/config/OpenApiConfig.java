package com.rpgmanager.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearer";

    /** O esquema "bearer" faz aparecer o botão "Authorize" no Swagger para colar o token. */
    @Bean
    public OpenAPI rpgManagerOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("RPG Campaign Manager API")
                        .version("v1")
                        .description("Gerenciamento de campanhas de RPG de mesa: campanhas, personagens, NPCs "
                                + "e sessões. Faça login em /api/auth/login e use o token em \"Authorize\"."))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
