package com.rpgmanager.character.dto;

import com.rpgmanager.character.CharacterStatus;
import com.rpgmanager.character.PlayerCharacter;
import com.rpgmanager.user.AppUser;

import java.time.Instant;

/** {@code ownerId}/{@code ownerName}: jogador dono do personagem (ausentes se ninguém é dono). */
public record CharacterResponse(
        Long id,
        Long campaignId,
        String name,
        String playerName,
        String characterClass,
        Integer level,
        CharacterStatus status,
        String backstory,
        Long ownerId,
        String ownerName,
        Instant createdAt,
        Instant updatedAt
) {
    public static CharacterResponse from(PlayerCharacter pc) {
        AppUser owner = pc.getOwner();
        return new CharacterResponse(
                pc.getId(),
                pc.getCampaign().getId(),
                pc.getName(),
                pc.getPlayerName(),
                pc.getCharacterClass(),
                pc.getLevel(),
                pc.getStatus(),
                pc.getBackstory(),
                owner != null ? owner.getId() : null,
                owner != null ? owner.getDisplayName() : null,
                pc.getCreatedAt(),
                pc.getUpdatedAt());
    }
}
