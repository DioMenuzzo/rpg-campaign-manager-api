package com.rpgmanager.npc;

import com.rpgmanager.campaign.Campaign;
import com.rpgmanager.campaign.CampaignService;
import com.rpgmanager.common.exception.ResourceNotFoundException;
import com.rpgmanager.membership.CampaignAccess;
import com.rpgmanager.membership.CampaignRole;
import com.rpgmanager.npc.dto.NpcRequest;
import com.rpgmanager.npc.dto.NpcResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Todos os participantes veem os NPCs, mas as notas secretas e as alterações são só do mestre. */
@Service
@Transactional(readOnly = true)
public class NpcService {

    private final NpcRepository repository;
    private final CampaignService campaignService;
    private final CampaignAccess access;

    public NpcService(NpcRepository repository, CampaignService campaignService, CampaignAccess access) {
        this.repository = repository;
        this.campaignService = campaignService;
        this.access = access;
    }

    public Page<NpcResponse> list(Long campaignId, NpcAttitude attitude, Pageable pageable) {
        boolean gm = access.requireMember(campaignId) == CampaignRole.GM;
        return repository.search(campaignId, attitude, pageable).map(npc -> NpcResponse.from(npc, gm));
    }

    public NpcResponse get(Long campaignId, Long id) {
        boolean gm = access.requireMember(campaignId) == CampaignRole.GM;
        return NpcResponse.from(findEntity(campaignId, id), gm);
    }

    @Transactional
    public NpcResponse create(Long campaignId, NpcRequest request) {
        access.requireGm(campaignId);
        Campaign campaign = campaignService.findEntity(campaignId);
        Npc npc = new Npc(campaign, request.name(), request.role(), request.location(),
                request.attitude(), request.alive(), request.description(), request.secretNotes());
        return NpcResponse.from(repository.saveAndFlush(npc), true);
    }

    @Transactional
    public NpcResponse update(Long campaignId, Long id, NpcRequest request) {
        access.requireGm(campaignId);
        Npc npc = findEntity(campaignId, id);
        npc.update(request.name(), request.role(), request.location(), request.attitude(),
                request.alive(), request.description(), request.secretNotes());
        return NpcResponse.from(repository.saveAndFlush(npc), true);
    }

    @Transactional
    public void delete(Long campaignId, Long id) {
        access.requireGm(campaignId);
        repository.delete(findEntity(campaignId, id));
    }

    private Npc findEntity(Long campaignId, Long id) {
        return repository.findByIdAndCampaignId(id, campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("NPC", id));
    }
}
