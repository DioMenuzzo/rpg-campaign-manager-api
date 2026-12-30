package com.rpgmanager.character.dto;

/** Novo dono do personagem; {@code userId} nulo deixa o personagem sem dono. */
public record OwnerRequest(Long userId) {
}
