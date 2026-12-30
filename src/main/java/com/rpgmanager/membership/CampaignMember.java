package com.rpgmanager.membership;

import com.rpgmanager.campaign.Campaign;
import com.rpgmanager.common.BaseEntity;
import com.rpgmanager.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Participação de um usuário numa campanha, com o papel dele (mestre ou jogador). */
@Entity
@Table(name = "campaign_members")
public class CampaignMember extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CampaignRole role;

    protected CampaignMember() {
        // exigido pelo JPA
    }

    public CampaignMember(Campaign campaign, AppUser user, CampaignRole role) {
        this.campaign = campaign;
        this.user = user;
        this.role = role;
    }

    public Campaign getCampaign() {
        return campaign;
    }

    public AppUser getUser() {
        return user;
    }

    public CampaignRole getRole() {
        return role;
    }
}
