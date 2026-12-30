package com.rpgmanager.membership.dto;

import com.rpgmanager.membership.CampaignMember;
import com.rpgmanager.membership.CampaignRole;

import java.time.Instant;

public record MemberResponse(Long userId, String displayName, CampaignRole role, Instant joinedAt) {

    public static MemberResponse from(CampaignMember member) {
        return new MemberResponse(
                member.getUser().getId(),
                member.getUser().getDisplayName(),
                member.getRole(),
                member.getCreatedAt());
    }
}
