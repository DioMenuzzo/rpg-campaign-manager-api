package com.rpgmanager.membership;

import com.rpgmanager.auth.CurrentUser;
import com.rpgmanager.common.exception.ForbiddenException;
import com.rpgmanager.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regras de permissão por campanha, usadas por todos os módulos.
 *
 * <p>Quem não participa da campanha recebe 404, como se ela não existisse: assim ninguém descobre
 * campanhas dos outros testando ids. Quem participa mas não tem o papel necessário recebe 403.</p>
 */
@Service
@Transactional(readOnly = true)
public class CampaignAccess {

    private final CampaignMemberRepository members;
    private final CurrentUser currentUser;

    public CampaignAccess(CampaignMemberRepository members, CurrentUser currentUser) {
        this.members = members;
        this.currentUser = currentUser;
    }

    /** Papel do usuário atual na campanha; 404 se ele não participa (ou se a campanha não existe). */
    public CampaignRole requireMember(Long campaignId) {
        return members.findByCampaignIdAndUserId(campaignId, currentUser.id())
                .map(CampaignMember::getRole)
                .orElseThrow(() -> new ResourceNotFoundException("Campanha", campaignId));
    }

    /** Só o mestre passa. */
    public void requireGm(Long campaignId) {
        if (requireMember(campaignId) != CampaignRole.GM) {
            throw new ForbiddenException("Apenas o mestre da campanha pode fazer isso");
        }
    }

    public Long currentUserId() {
        return currentUser.id();
    }
}
