package com.rpgmanager.campaign;

import com.rpgmanager.campaign.dto.CampaignRequest;
import com.rpgmanager.campaign.dto.CampaignResponse;
import com.rpgmanager.common.exception.ResourceNotFoundException;
import com.rpgmanager.membership.CampaignAccess;
import com.rpgmanager.membership.CampaignMember;
import com.rpgmanager.membership.CampaignMemberRepository;
import com.rpgmanager.membership.CampaignRole;
import com.rpgmanager.user.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class CampaignService {

    private final CampaignRepository repository;
    private final ApplicationEventPublisher events;
    private final CampaignAccess access;
    private final CampaignMemberRepository members;
    private final UserRepository users;

    public CampaignService(CampaignRepository repository, ApplicationEventPublisher events, CampaignAccess access,
                           CampaignMemberRepository members, UserRepository users) {
        this.repository = repository;
        this.events = events;
        this.access = access;
        this.members = members;
        this.users = users;
    }

    /** Só as campanhas de que o usuário participa, cada uma com o papel dele. */
    public Page<CampaignResponse> list(GameSystem gameSystem, CampaignStatus status, Pageable pageable) {
        Long userId = access.currentUserId();
        Page<Campaign> page = repository.searchForUser(userId, gameSystem, status, pageable);
        Map<Long, CampaignRole> roles = members
                .findByUserIdAndCampaignIdIn(userId, page.map(Campaign::getId).getContent())
                .stream()
                .collect(Collectors.toMap(m -> m.getCampaign().getId(), CampaignMember::getRole));
        return page.map(c -> CampaignResponse.from(c, roles.get(c.getId())));
    }

    public CampaignResponse get(Long id) {
        CampaignRole role = access.requireMember(id);
        return CampaignResponse.from(findEntity(id), role);
    }

    /** Quem cria a campanha vira o mestre dela. */
    @Transactional
    public CampaignResponse create(CampaignRequest request) {
        Campaign campaign = repository.saveAndFlush(new Campaign(
                request.name(), request.gameSystem(), request.status(),
                request.gameMaster(), request.description()));
        members.save(new CampaignMember(campaign, users.getReferenceById(access.currentUserId()), CampaignRole.GM));
        return CampaignResponse.from(campaign, CampaignRole.GM);
    }

    @Transactional
    public CampaignResponse update(Long id, CampaignRequest request) {
        access.requireGm(id);
        Campaign campaign = findEntity(id);
        campaign.update(request.name(), request.gameSystem(), request.status(),
                request.gameMaster(), request.description());
        return CampaignResponse.from(repository.saveAndFlush(campaign), CampaignRole.GM);
    }

    /**
     * Personagens, NPCs, sessões e participantes são removidos em cascata pelo PostgreSQL (ON DELETE CASCADE).
     * As fichas no MongoDB são removidas por um listener do evento, após o commit.
     */
    @Transactional
    public void delete(Long id) {
        access.requireGm(id);
        repository.delete(findEntity(id));
        events.publishEvent(new CampaignDeletedEvent(id));
    }

    /**
     * Usado pelos outros módulos para obter a campanha-pai (404 se não existir).
     * Não checa permissão: quem chama já deve ter passado por {@link CampaignAccess}.
     */
    public Campaign findEntity(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Campanha", id));
    }
}
