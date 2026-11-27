package com.cubetech.eventregistration.service;

import java.security.SecureRandom;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class TicketCodes {
    private static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    private final SecureRandom random = new SecureRandom();

    public String generate() {
        StringBuilder code = new StringBuilder(26);
        for (int index = 0; index < 26; index++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    public String normalize(String code) {
        return code == null ? "" : code.strip().toUpperCase(Locale.ROOT).replace("-", "").replace(" ", "");
    }

    public boolean isValid(String code) {
        return code.matches("[0-9A-HJKMNP-TV-Z]{26}");
    }
}
