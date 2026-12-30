package com.rpgmanager.membership;

import com.rpgmanager.campaign.Campaign;
import com.rpgmanager.campaign.CampaignRepository;
import com.rpgmanager.campaign.dto.CampaignResponse;
import com.rpgmanager.common.exception.BusinessRuleException;
import com.rpgmanager.common.exception.ForbiddenException;
import com.rpgmanager.common.exception.ResourceNotFoundException;
import com.rpgmanager.membership.dto.InviteCodeResponse;
import com.rpgmanager.membership.dto.MemberResponse;
import com.rpgmanager.user.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class MembershipService {

    private final CampaignMemberRepository members;
    private final CampaignRepository campaigns;
    private final UserRepository users;
    private final CampaignAccess access;
    private final InviteCodeGenerator codeGenerator;
    private final ApplicationEventPublisher events;

    public MembershipService(CampaignMemberRepository members, CampaignRepository campaigns, UserRepository users,
                             CampaignAccess access, InviteCodeGenerator codeGenerator,
                             ApplicationEventPublisher events) {
        this.members = members;
        this.campaigns = campaigns;
        this.users = users;
        this.access = access;
        this.codeGenerator = codeGenerator;
        this.events = events;
    }

    public List<MemberResponse> list(Long campaignId) {
        access.requireMember(campaignId);
        return members.findMembersOf(campaignId).stream().map(MemberResponse::from).toList();
    }

    /** Gera um código novo. O anterior para de funcionar (útil se ele vazou). */
    @Transactional
    public InviteCodeResponse regenerateInviteCode(Long campaignId) {
        access.requireGm(campaignId);
        Campaign campaign = findCampaign(campaignId);
        String code;
        do {
            code = codeGenerator.next();
        } while (campaigns.existsByInviteCode(code));
        campaign.changeInviteCode(code);
        campaigns.saveAndFlush(campaign);
        return new InviteCodeResponse(code);
    }

    /** Desliga os convites: ninguém novo entra até o mestre gerar outro código. */
    @Transactional
    public void disableInviteCode(Long campaignId) {
        access.requireGm(campaignId);
        Campaign campaign = findCampaign(campaignId);
        campaign.changeInviteCode(null);
        campaigns.saveAndFlush(campaign);
    }

    /** Entra como jogador. Se já participa, só devolve a campanha (pode clicar no convite duas vezes). */
    @Transactional
    public CampaignResponse join(String inviteCode) {
        String code = inviteCode.trim().toUpperCase(Locale.ROOT);
        Campaign campaign = campaigns.findByInviteCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Nenhuma campanha encontrada com este código de convite"));
        Long userId = access.currentUserId();
        CampaignMember member = members.findByCampaignIdAndUserId(campaign.getId(), userId)
                .orElseGet(() -> members.saveAndFlush(
                        new CampaignMember(campaign, users.getReferenceById(userId), CampaignRole.PLAYER)));
        return CampaignResponse.from(campaign, member.getRole());
    }

    /**
     * O mestre remove um jogador, ou o próprio jogador sai. O mestre não pode sair: para encerrar,
     * ele exclui a campanha. Os personagens do jogador continuam na campanha, mas ficam sem dono.
     */
    @Transactional
    public void remove(Long campaignId, Long userId) {
        CampaignRole myRole = access.requireMember(campaignId);
        boolean leavingMyself = userId.equals(access.currentUserId());
        if (!leavingMyself && myRole != CampaignRole.GM) {
            throw new ForbiddenException("Apenas o mestre pode remover outros participantes");
        }
        CampaignMember member = members.findByCampaignIdAndUserId(campaignId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Participante", userId));
        if (member.getRole() == CampaignRole.GM) {
            throw new BusinessRuleException("O mestre não pode sair da própria campanha; exclua a campanha se quiser encerrá-la");
        }
        members.delete(member);
        events.publishEvent(new MemberRemovedEvent(campaignId, userId));
    }

    private Campaign findCampaign(Long campaignId) {
        return campaigns.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Campanha", campaignId));
    }
}
