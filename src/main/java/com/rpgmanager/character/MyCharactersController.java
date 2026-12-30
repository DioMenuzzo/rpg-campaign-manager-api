package com.rpgmanager.character;

import com.rpgmanager.character.dto.CharacterResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/me/characters")
@Tag(name = "Personagens")
public class MyCharactersController {

    private final CharacterService service;

    public MyCharactersController(CharacterService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Meus personagens, em todas as campanhas de que participo")
    public List<CharacterResponse> mine() {
        return service.mine();
    }
}
