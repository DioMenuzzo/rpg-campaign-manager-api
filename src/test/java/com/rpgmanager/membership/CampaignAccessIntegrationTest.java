package com.rpgmanager.membership;

import com.jayway.jsonpath.JsonPath;
import com.rpgmanager.support.IntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cenário de mesa: um mestre, uma jogadora convidada e um estranho que não participa. */
class CampaignAccessIntegrationTest extends IntegrationTestBase {

    private static final String DND_SHEET = """
            {"system": "DND_5E",
             "classes": [{"name": "Wizard", "level": 1}],
             "abilities": {"strength": 8, "dexterity": 14, "constitution": 12,
                           "intelligence": 16, "wisdom": 10, "charisma": 10},
             "hitPoints": {"max": 7, "current": 7}}
            """;

    private TestUser gm;
    private TestUser player;
    private TestUser stranger;
    private long campaignId;

    @BeforeEach
    void setUpTable() throws Exception {
        gm = registerUser("Mestre");
        player = registerUser("Jogadora");
        stranger = registerUser("Estranho");

        campaignId = id(mockMvc.perform(post("/api/campaigns").with(as(gm))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Mesa de sexta", "gameSystem": "DND_5E"}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());

        String inviteCode = JsonPath.read(mockMvc.perform(post("/api/campaigns/{id}/invite-code", campaignId)
                        .with(as(gm)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.inviteCode");

        // Digitado em minúsculas, como alguém faria no celular
        mockMvc.perform(post("/api/campaigns/join").with(as(player))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"inviteCode": "%s"}
                                """.formatted(inviteCode.toLowerCase())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(campaignId))
                .andExpect(jsonPath("$.myRole").value("PLAYER"))
                .andExpect(jsonPath("$.inviteCode").doesNotExist());
    }

    @Test
    void outsidersCannotSeeTheCampaign() throws Exception {
        mockMvc.perform(get("/api/campaigns/{id}", campaignId).with(as(stranger)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/campaigns/{id}/characters", campaignId).with(as(stranger)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/campaigns").with(as(stranger)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void campaignListShowsMyRole() throws Exception {
        mockMvc.perform(get("/api/campaigns").with(as(player)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(campaignId))
                .andExpect(jsonPath("$.content[0].myRole").value("PLAYER"));

        mockMvc.perform(get("/api/campaigns/{id}/members", campaignId).with(as(player)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].role").value("GM"))
                .andExpect(jsonPath("$[1].displayName").value("Jogadora"));
    }

    @Test
    void playerCannotChangeCampaignNorNpcsNorSessions() throws Exception {
        mockMvc.perform(put("/api/campaigns/{id}", campaignId).with(as(player))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Tomei a mesa", "gameSystem": "DND_5E"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Acesso negado"));

        mockMvc.perform(post("/api/campaigns/{id}/npcs", campaignId).with(as(player))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "NPC pirata"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/campaigns/{id}/sessions", campaignId).with(as(player))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sessionNumber": 1}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/campaigns/{id}", campaignId).with(as(player)))
                .andExpect(status().isForbidden());
    }

    @Test
    void npcSecretNotesAreOnlyForTheGameMaster() throws Exception {
        long npcId = id(mockMvc.perform(post("/api/campaigns/{id}/npcs", campaignId).with(as(gm))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Conselheiro Ulric", "secretNotes": "É o traidor"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.secretNotes").value("É o traidor"))
                .andReturn().getResponse().getContentAsString());

        mockMvc.perform(get("/api/campaigns/{cid}/npcs/{id}", campaignId, npcId).with(as(player)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Conselheiro Ulric"))
                .andExpect(jsonPath("$.secretNotes").doesNotExist());

        mockMvc.perform(get("/api/campaigns/{cid}/npcs", campaignId).with(as(player)))
                .andExpect(jsonPath("$.content[0].secretNotes").doesNotExist());
    }

    @Test
    void playerOwnsTheCharactersTheyCreate() throws Exception {
        long mine = createCharacter(player, "Lyra");
        long gmCharacter = createCharacter(gm, "Capanga do mestre");

        // A jogadora edita o próprio personagem e a ficha dele...
        mockMvc.perform(put("/api/campaigns/{cid}/characters/{id}/sheet", campaignId, mine).with(as(player))
                        .contentType(MediaType.APPLICATION_JSON).content(DND_SHEET))
                .andExpect(status().isOk());

        // ...vê o dos outros, mas não altera
        mockMvc.perform(get("/api/campaigns/{cid}/characters/{id}", campaignId, gmCharacter).with(as(player)))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/campaigns/{cid}/characters/{id}/sheet", campaignId, gmCharacter)
                        .with(as(player))
                        .contentType(MediaType.APPLICATION_JSON).content(DND_SHEET))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/campaigns/{cid}/characters/{id}", campaignId, gmCharacter).with(as(player)))
                .andExpect(status().isForbidden());

        // O mestre pode ler a ficha da jogadora
        mockMvc.perform(get("/api/campaigns/{cid}/characters/{id}/sheet", campaignId, mine).with(as(gm)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/me/characters").with(as(player)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Lyra"))
                .andExpect(jsonPath("$[0].ownerName").value("Jogadora"));
    }

    @Test
    void gameMasterAssignsOwnerOnlyToMembers() throws Exception {
        long characterId = createCharacter(gm, "Personagem pronto");

        mockMvc.perform(put("/api/campaigns/{cid}/characters/{id}/owner", campaignId, characterId).with(as(gm))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId": %d}
                                """.formatted(stranger.id())))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(put("/api/campaigns/{cid}/characters/{id}/owner", campaignId, characterId).with(as(gm))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId": %d}
                                """.formatted(player.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerId").value(player.id()));

        mockMvc.perform(put("/api/campaigns/{cid}/characters/{id}/owner", campaignId, characterId)
                        .with(as(player))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\": null}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void leavingTheCampaignRemovesAccessAndOwnership() throws Exception {
        long characterId = createCharacter(player, "Viajante");

        // O mestre não pode sair da própria campanha
        mockMvc.perform(delete("/api/campaigns/{cid}/members/{uid}", campaignId, gm.id()).with(as(gm)))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(delete("/api/campaigns/{cid}/members/{uid}", campaignId, player.id()).with(as(player)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/campaigns/{id}", campaignId).with(as(player)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/campaigns/{cid}/characters/{id}", campaignId, characterId).with(as(gm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Viajante"))
                .andExpect(jsonPath("$.ownerId").doesNotExist());
    }

    @Test
    void disabledInviteCodeStopsWorking() throws Exception {
        String code = JsonPath.read(mockMvc.perform(post("/api/campaigns/{id}/invite-code", campaignId)
                        .with(as(gm)))
                .andReturn().getResponse().getContentAsString(), "$.inviteCode");

        mockMvc.perform(delete("/api/campaigns/{id}/invite-code", campaignId).with(as(gm)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/campaigns/join").with(as(stranger))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"inviteCode": "%s"}
                                """.formatted(code)))
                .andExpect(status().isNotFound());
    }

    private long createCharacter(TestUser user, String name) throws Exception {
        return id(mockMvc.perform(post("/api/campaigns/{cid}/characters", campaignId).with(as(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "%s"}
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private static long id(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }
}
