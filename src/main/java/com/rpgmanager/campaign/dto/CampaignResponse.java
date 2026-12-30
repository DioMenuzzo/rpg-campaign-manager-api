package com.rpgmanager.campaign.dto;

import com.rpgmanager.campaign.Campaign;
import com.rpgmanager.campaign.CampaignStatus;
import com.rpgmanager.campaign.GameSystem;
import com.rpgmanager.membership.CampaignRole;

import java.time.Instant;

/**
 * {@code myRole} diz se quem pediu é mestre ou jogador nesta campanha (o front usa para mostrar ou
 * esconder botões). {@code inviteCode} só aparece para o mestre.
 */
public record CampaignResponse(
        Long id,
        String name,
        GameSystem gameSystem,
        CampaignStatus status,
        String gameMaster,
        String description,
        CampaignRole myRole,
        String inviteCode,
        Instant createdAt,
        Instant updatedAt
) {
    public static CampaignResponse from(Campaign campaign, CampaignRole myRole) {
        return new CampaignResponse(
                campaign.getId(),
                campaign.getName(),
                campaign.getGameSystem(),
                campaign.getStatus(),
                campaign.getGameMaster(),
                campaign.getDescription(),
                myRole,
                myRole == CampaignRole.GM ? campaign.getInviteCode() : null,
                campaign.getCreatedAt(),
                campaign.getUpdatedAt());
    }
}
