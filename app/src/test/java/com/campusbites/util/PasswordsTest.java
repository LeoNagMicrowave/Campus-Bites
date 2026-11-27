package com.campusbites.util;

import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PasswordsTest {
    // Independent PBKDF2-HMAC-SHA256 vector in the format already stored by v1.
    private static final String LEGACY = "210000:AAECAwQFBgcICQoLDA0ODw==:"
            + "YjPIGcqgABO7bI25GTwyVWpmXeP+O3PuEm3NYF6OsXA=";

    @Test void existingCredentialsRemainCompatible() {
        assertTrue(Passwords.verify("legacy-pass".toCharArray(), LEGACY));
        assertFalse(Passwords.verify("wrong-password".toCharArray(), LEGACY));
    }

    @Test void newHashesUseIndependentSalts() {
        char[] password = "test-only-password".toCharArray();
        String first = Passwords.hash(password);
        String second = Passwords.hash(password);
        assertNotEquals(first, second);
        assertTrue(Passwords.verify(password, first));
        assertTrue(Passwords.verify(password, second));
    }

    @Test void corruptHashesFailWithoutExpensiveDerivation() {
        char[] password = "legacy-pass".toCharArray();
        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
            assertFalse(Passwords.verify(password, null));
            assertFalse(Passwords.verify(null, LEGACY));
            for (String stored : List.of("", LEGACY + ":extra", LEGACY + ":",
                    LEGACY.replace("210000:", "2147483647:"),
                    LEGACY.replace("210000:", "-1:"), LEGACY.replace("210000:", "0:"),
                    LEGACY.replace("210000:", "not-a-number:"), "210000:%%%:%%%",
                    "210000:AA==:AA==", "210000::", "x".repeat(129))) {
                assertFalse(Passwords.verify(password, stored), stored);
            }
        });
    }
}
