package com.rpgmanager.user;

import com.rpgmanager.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.util.Locale;

/**
 * Pessoa que usa o sistema (mestre ou jogador). Chamado AppUser para não confundir com o
 * {@code User} do Spring Security. O papel (mestre/jogador) é por campanha, em {@code CampaignMember}.
 */
@Entity
@Table(name = "users")
public class AppUser extends BaseEntity {

    @Column(nullable = false, length = 254, unique = true)
    private String email;

    @Column(name = "display_name", nullable = false, length = 80)
    private String displayName;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    protected AppUser() {
        // exigido pelo JPA
    }

    public AppUser(String email, String displayName, String passwordHash) {
        this.email = normalizeEmail(email);
        this.displayName = displayName.trim();
        this.passwordHash = passwordHash;
    }

    /** E-mail é comparado sem diferenciar maiúsculas: "Gio@X.com" e "gio@x.com" são a mesma conta. */
    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public String getEmail() {
        return email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }
}
