package com.rpgmanager.character;

import com.rpgmanager.campaign.Campaign;
import com.rpgmanager.campaign.CampaignService;
import com.rpgmanager.campaign.GameSystem;
import com.rpgmanager.character.dto.CharacterRequest;
import com.rpgmanager.character.dto.CharacterResponse;
import com.rpgmanager.common.exception.BusinessRuleException;
import com.rpgmanager.common.exception.ForbiddenException;
import com.rpgmanager.common.exception.ResourceNotFoundException;
import com.rpgmanager.membership.CampaignAccess;
import com.rpgmanager.membership.CampaignMemberRepository;
import com.rpgmanager.membership.CampaignRole;
import com.rpgmanager.membership.MemberRemovedEvent;
import com.rpgmanager.user.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Regras: qualquer participante vê os personagens da campanha. O mestre cria e edita qualquer um.
 * O jogador cria personagens que já nascem dele, e só edita ou exclui os próprios.
 */
@Service
@Transactional(readOnly = true)
public class CharacterService {

    private final PlayerCharacterRepository repository;
    private final CampaignService campaignService;
    private final CampaignAccess access;
    private final CampaignMemberRepository members;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    public CharacterService(PlayerCharacterRepository repository, CampaignService campaignService,
                            CampaignAccess access, CampaignMemberRepository members, UserRepository users,
                            ApplicationEventPublisher events) {
        this.repository = repository;
        this.campaignService = campaignService;
        this.access = access;
        this.members = members;
        this.users = users;
        this.events = events;
    }

    public Page<CharacterResponse> list(Long campaignId, Pageable pageable) {
        access.requireMember(campaignId);
        return repository.findByCampaignId(campaignId, pageable).map(CharacterResponse::from);
    }

    public CharacterResponse get(Long campaignId, Long id) {
        access.requireMember(campaignId);
        return CharacterResponse.from(findEntity(campaignId, id));
    }

    /** Personagens do usuário atual em todas as campanhas (tela "meus personagens"). */
    public List<CharacterResponse> mine() {
        return repository.findByOwnerIdOrderByNameAsc(access.currentUserId()).stream()
                .map(CharacterResponse::from)
                .toList();
    }

    @Transactional
    public CharacterResponse create(Long campaignId, CharacterRequest request) {
        CampaignRole role = access.requireMember(campaignId);
        Campaign campaign = campaignService.findEntity(campaignId);
        PlayerCharacter pc = new PlayerCharacter(campaign, request.name(), request.playerName(),
                request.characterClass(), request.level(), request.status(), request.backstory());
        if (role == CampaignRole.PLAYER) {
            pc.changeOwner(users.getReferenceById(access.currentUserId()));
        }
        return CharacterResponse.from(repository.saveAndFlush(pc));
    }

    @Transactional
    public CharacterResponse update(Long campaignId, Long id, CharacterRequest request) {
        PlayerCharacter pc = findEditable(campaignId, id);
        pc.update(request.name(), request.playerName(), request.characterClass(),
                request.level(), request.status(), request.backstory());
        return CharacterResponse.from(repository.saveAndFlush(pc));
    }

    /** Só o mestre escolhe o dono, e o dono precisa participar da campanha. */
    @Transactional
    public CharacterResponse changeOwner(Long campaignId, Long id, Long ownerId) {
        access.requireGm(campaignId);
        PlayerCharacter pc = findEntity(campaignId, id);
        if (ownerId == null) {
            pc.changeOwner(null);
        } else {
            if (!members.existsByCampaignIdAndUserId(campaignId, ownerId)) {
                throw new BusinessRuleException("O usuário %d não participa desta campanha".formatted(ownerId));
            }
            pc.changeOwner(users.getReferenceById(ownerId));
        }
        return CharacterResponse.from(repository.saveAndFlush(pc));
    }

    @Transactional
    public void delete(Long campaignId, Long id) {
        repository.delete(findEditable(campaignId, id));
        events.publishEvent(new CharacterDeletedEvent(campaignId, id));
    }

    /** Sistema da campanha, para quem pode ver o personagem (qualquer participante). */
    public GameSystem gameSystemForReading(Long campaignId, Long id) {
        access.requireMember(campaignId);
        return findEntity(campaignId, id).getCampaign().getGameSystem();
    }

    /** Sistema da campanha, para quem pode alterar o personagem e a ficha (mestre ou dono). */
    public GameSystem gameSystemForEditing(Long campaignId, Long id) {
        return findEditable(campaignId, id).getCampaign().getGameSystem();
    }

    /** Jogador saiu da campanha: os personagens dele ficam, mas sem dono. Roda na mesma transação. */
    @EventListener
    @Transactional
    public void onMemberRemoved(MemberRemovedEvent event) {
        repository.clearOwner(event.campaignId(), event.userId());
    }

    private PlayerCharacter findEditable(Long campaignId, Long id) {
        CampaignRole role = access.requireMember(campaignId);
        PlayerCharacter pc = findEntity(campaignId, id);
        if (role != CampaignRole.GM && !pc.isOwnedBy(access.currentUserId())) {
            throw new ForbiddenException("Só o mestre ou o dono do personagem pode alterá-lo");
        }
        return pc;
    }

    private PlayerCharacter findEntity(Long campaignId, Long id) {
        return repository.findByIdAndCampaignId(id, campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Personagem", id));
    }
}
