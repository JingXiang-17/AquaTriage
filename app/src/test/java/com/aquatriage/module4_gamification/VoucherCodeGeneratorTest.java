package com.aquatriage.module4_gamification;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class VoucherCodeGeneratorTest {

    @Test
    public void codeIsPrefixPlusFourCharacters() {
        String code = VoucherCodeGenerator.newCode();

        assertTrue(code, code.matches("AQUA-[A-Z0-9]{4}"));
    }

    @Test
    public void codesNeverContainEasilyConfusedCharacters() {
        // Letters except I and O, digits except 0 and 1; checked over many codes because they are random
        for (int i = 0; i < 1000; i++) {
            String code = VoucherCodeGenerator.newCode();
            assertTrue(code, code.substring(5).matches("[A-HJ-NP-Z2-9]{4}"));
        }
    }
}