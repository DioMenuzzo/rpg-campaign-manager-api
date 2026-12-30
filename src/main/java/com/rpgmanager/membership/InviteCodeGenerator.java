package com.rpgmanager.membership;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Códigos curtos e fáceis de ditar na mesa: 8 caracteres, sem os que se confundem (0/O, 1/I/L).
 * São 31^8 (mais de 850 bilhões) combinações, geradas com SecureRandom.
 */
@Component
public class InviteCodeGenerator {

    static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    static final int LENGTH = 8;

    private final SecureRandom random = new SecureRandom();

    public String next() {
        StringBuilder code = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}
