package com.rpgmanager.campaign;

import com.rpgmanager.campaign.dto.CampaignRequest;
import com.rpgmanager.campaign.dto.CampaignResponse;
import com.rpgmanager.common.exception.ForbiddenException;
import com.rpgmanager.common.exception.ResourceNotFoundException;
import com.rpgmanager.membership.CampaignAccess;
import com.rpgmanager.membership.CampaignMember;
import com.rpgmanager.membership.CampaignMemberRepository;
import com.rpgmanager.membership.CampaignRole;
import com.rpgmanager.user.AppUser;
import com.rpgmanager.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CampaignServiceTest {

    @Mock
    private CampaignRepository repository;

    @Mock
    private ApplicationEventPublisher events;

    @Mock
    private CampaignAccess access;

    @Mock
    private CampaignMemberRepository members;

    @Mock
    private UserRepository users;

    @InjectMocks
    private CampaignService service;

    @Test
    void createMakesTheCreatorGameMasterAndDefaultsStatusToPlanning() {
        AppUser creator = new AppUser("gm@test.local", "Mestre", "hash");
        when(access.currentUserId()).thenReturn(1L);
        when(users.getReferenceById(1L)).thenReturn(creator);
        when(repository.saveAndFlush(any(Campaign.class))).thenAnswer(inv -> inv.getArgument(0));

        CampaignResponse response = service.create(
                new CampaignRequest("Nova campanha", GameSystem.DND_5E, null, "Mestre", null));

        assertThat(response.status()).isEqualTo(CampaignStatus.PLANNING);
        assertThat(response.gameSystem()).isEqualTo(GameSystem.DND_5E);
        assertThat(response.myRole()).isEqualTo(CampaignRole.GM);

        ArgumentCaptor<CampaignMember> member = ArgumentCaptor.forClass(CampaignMember.class);
        verify(members).save(member.capture());
        assertThat(member.getValue().getRole()).isEqualTo(CampaignRole.GM);
        assertThat(member.getValue().getUser()).isSameAs(creator);
    }

    @Test
    void updateKeepsStatusWhenOmitted() {
        Campaign existing = new Campaign("Antiga", GameSystem.DND_5E, CampaignStatus.ACTIVE, "Mestre", null);
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(existing)).thenReturn(existing);

        CampaignResponse response = service.update(1L,
                new CampaignRequest("Renomeada", GameSystem.ORDEM_PARANORMAL, null, "Mestre", "nova descrição"));

        verify(access).requireGm(1L);
        assertThat(response.name()).isEqualTo("Renomeada");
        assertThat(response.gameSystem()).isEqualTo(GameSystem.ORDEM_PARANORMAL);
        assertThat(response.status()).isEqualTo(CampaignStatus.ACTIVE);
    }

    @Test
    void updateIsBlockedForPlayers() {
        doThrow(new ForbiddenException("Apenas o mestre")).when(access).requireGm(1L);

        assertThatThrownBy(() -> service.update(1L,
                new CampaignRequest("Tentativa", GameSystem.DND_5E, null, null, null)))
                .isInstanceOf(ForbiddenException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void getThrowsNotFoundWhenMissing() {
        when(access.requireMember(42L)).thenReturn(CampaignRole.GM);
        when(repository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(42L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("42");
    }

    @Test
    void deletePublishesEventForCleanup() {
        Campaign existing = new Campaign("Fim", GameSystem.DND_5E, CampaignStatus.FINISHED, "Mestre", null);
        when(repository.findById(7L)).thenReturn(Optional.of(existing));

        service.delete(7L);

        verify(access).requireGm(7L);
        verify(repository).delete(existing);
        verify(events).publishEvent(new CampaignDeletedEvent(7L));
    }
}
