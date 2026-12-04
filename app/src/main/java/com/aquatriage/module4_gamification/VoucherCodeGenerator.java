package com.aquatriage.module4_gamification;

import java.security.SecureRandom;

/** Makes single-use voucher codes like AQUA-7K9P. */
public final class VoucherCodeGenerator {

    // No 0/O or 1/I, so codes are easy to read aloud at the counter
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 4;
    private static final SecureRandom RANDOM = new SecureRandom();

    private VoucherCodeGenerator() {
        // Utility class: no objects needed, just call newCode()
    }

    public static String newCode() {
        StringBuilder code = new StringBuilder("AQUA-");
        for (int i = 0; i < CODE_LENGTH; i++) {
            int index = RANDOM.nextInt(ALPHABET.length());
            code.append(ALPHABET.charAt(index));
        }
        return code.toString();
    }
}