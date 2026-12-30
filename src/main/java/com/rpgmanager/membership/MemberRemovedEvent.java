package com.rpgmanager.membership;

/** Publicado quando um jogador sai (ou é removido) de uma campanha. */
public record MemberRemovedEvent(Long campaignId, Long userId) {
}
