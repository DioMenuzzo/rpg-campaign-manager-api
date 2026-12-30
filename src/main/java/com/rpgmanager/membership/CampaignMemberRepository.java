package com.rpgmanager.membership;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CampaignMemberRepository extends JpaRepository<CampaignMember, Long> {

    Optional<CampaignMember> findByCampaignIdAndUserId(Long campaignId, Long userId);

    boolean existsByCampaignIdAndUserId(Long campaignId, Long userId);

    /** Papéis do usuário numa página de campanhas, numa consulta só (evita uma consulta por campanha). */
    List<CampaignMember> findByUserIdAndCampaignIdIn(Long userId, Collection<Long> campaignIds);

    @Query("""
            select m from CampaignMember m join fetch m.user
            where m.campaign.id = :campaignId
            order by m.role, m.user.displayName
            """)
    List<CampaignMember> findMembersOf(@Param("campaignId") Long campaignId);
}
