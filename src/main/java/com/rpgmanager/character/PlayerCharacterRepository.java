package com.rpgmanager.character;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PlayerCharacterRepository extends JpaRepository<PlayerCharacter, Long> {

    /** Já traz o dono junto, para não fazer uma consulta extra por personagem ao montar a resposta. */
    @EntityGraph(attributePaths = "owner")
    Page<PlayerCharacter> findByCampaignId(Long campaignId, Pageable pageable);

    Optional<PlayerCharacter> findByIdAndCampaignId(Long id, Long campaignId);

    @EntityGraph(attributePaths = {"owner", "campaign"})
    List<PlayerCharacter> findByOwnerIdOrderByNameAsc(Long ownerId);

    @Modifying
    @Query("update PlayerCharacter p set p.owner = null where p.campaign.id = :campaignId and p.owner.id = :userId")
    int clearOwner(@Param("campaignId") Long campaignId, @Param("userId") Long userId);
}
