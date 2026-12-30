package com.rpgmanager.support;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.lifecycle.Startables;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base dos testes de integração: sobe PostgreSQL e MongoDB reais em containers (Testcontainers).
 *
 * <p>Os containers são "singleton": iniciados uma única vez no bloco estático e compartilhados por
 * todas as classes de teste. Isso combina com o cache de contexto do Spring, que reaproveita a mesma
 * aplicação entre classes; se cada classe tivesse seus próprios containers, o contexto em cache
 * continuaria apontando para containers já parados.</p>
 */
@SpringBootTest(properties = "rpg.security.jwt.secret=segredo-so-para-testes-0123456789abcdef")
@AutoConfigureMockMvc
public abstract class IntegrationTestBase {

    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @ServiceConnection
    static final MongoDBContainer mongo = new MongoDBContainer("mongo:8.0");

    static {
        Startables.deepStart(postgres, mongo).join();
    }

    @Autowired
    protected MockMvc mockMvc;

    /** Usuário criado no teste, com o token para mandar nas requisições. */
    protected record TestUser(long id, String email, String token) {
    }

    /** Cadastra um usuário novo (e-mail único por chamada) e devolve o token dele. */
    protected TestUser registerUser(String displayName) throws Exception {
        String email = "user-" + UUID.randomUUID() + "@test.local";
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "senha-forte-123", "displayName": "%s"}
                                """.formatted(email, displayName)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.user.id");
        return new TestUser(id.longValue(), email, JsonPath.read(body, "$.accessToken"));
    }

    /** Uso: {@code mockMvc.perform(get(...).with(as(user)))}. */
    protected static RequestPostProcessor as(TestUser user) {
        return request -> {
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + user.token());
            return request;
        };
    }
}
