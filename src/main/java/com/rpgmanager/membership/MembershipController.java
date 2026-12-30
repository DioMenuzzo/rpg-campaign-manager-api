package com.rpgmanager.membership;

import com.rpgmanager.campaign.dto.CampaignResponse;
import com.rpgmanager.membership.dto.InviteCodeResponse;
import com.rpgmanager.membership.dto.JoinRequest;
import com.rpgmanager.membership.dto.MemberResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/campaigns")
@Tag(name = "Participantes e convites")
public class MembershipController {

    private final MembershipService service;

    public MembershipController(MembershipService service) {
        this.service = service;
    }

    @GetMapping("/{campaignId}/members")
    @Operation(summary = "Lista mestre e jogadores da campanha")
    public List<MemberResponse> list(@PathVariable Long campaignId) {
        return service.list(campaignId);
    }

    @PostMapping("/{campaignId}/invite-code")
    @Operation(summary = "Gera um novo código de convite (só o mestre). O código anterior deixa de valer")
    public InviteCodeResponse regenerateInviteCode(@PathVariable Long campaignId) {
        return service.regenerateInviteCode(campaignId);
    }

    @DeleteMapping("/{campaignId}/invite-code")
    @Operation(summary = "Desliga os convites da campanha (só o mestre)")
    public ResponseEntity<Void> disableInviteCode(@PathVariable Long campaignId) {
        service.disableInviteCode(campaignId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/join")
    @Operation(summary = "Entra numa campanha como jogador usando o código de convite")
    public CampaignResponse join(@Valid @RequestBody JoinRequest request) {
        return service.join(request.inviteCode());
    }

    @DeleteMapping("/{campaignId}/members/{userId}")
    @Operation(summary = "Remove um jogador (mestre) ou sai da campanha (o próprio jogador)")
    public ResponseEntity<Void> remove(@PathVariable Long campaignId, @PathVariable Long userId) {
        service.remove(campaignId, userId);
        return ResponseEntity.noContent().build();
    }
}
