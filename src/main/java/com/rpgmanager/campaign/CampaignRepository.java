package com.rpgmanager.campaign;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CampaignRepository extends JpaRepository<Campaign, Long> {

    /** Campanhas de que o usuário participa (como mestre ou jogador). Filtros nulos são ignorados. */
    @Query("""
            select c from Campaign c
            where exists (select m.id from CampaignMember m where m.campaign = c and m.user.id = :userId)
              and (:gameSystem is null or c.gameSystem = :gameSystem)
              and (:status is null or c.status = :status)
            """)
    Page<Campaign> searchForUser(@Param("userId") Long userId,
                                 @Param("gameSystem") GameSystem gameSystem,
                                 @Param("status") CampaignStatus status,
                                 Pageable pageable);

    Optional<Campaign> findByInviteCode(String inviteCode);

    boolean existsByInviteCode(String inviteCode);
}
