package com.ai_powered_code_editor.security;

import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecoveryTokenCipherTest {
    private final RecoveryTokenCipher cipher =
            new RecoveryTokenCipher(Base64.getEncoder().encodeToString(new byte[32]));

    @Test void roundTripUsesRandomIv() {
        UUID id = UUID.randomUUID();
        String raw = "example-token";
        String first = cipher.encrypt(id, raw);
        String second = cipher.encrypt(id, raw);
        assertNotEquals(first, second);
        assertEquals(raw, cipher.decrypt(id, first));
        assertEquals(raw, cipher.decrypt(id, second));
    }
    @Test void rejectsWrongTokenIdAndTampering() {
        UUID id = UUID.randomUUID();
        String encrypted = cipher.encrypt(id, "example-token");
        assertThrows(IllegalStateException.class, () -> cipher.decrypt(UUID.randomUUID(), encrypted));
        byte[] bytes = Base64.getDecoder().decode(encrypted);
        bytes[bytes.length - 1] ^= 1;
        assertThrows(IllegalStateException.class,
                () -> cipher.decrypt(id, Base64.getEncoder().encodeToString(bytes)));
    }
    @Test void rejectsInvalidKeySize() {
        assertThrows(IllegalArgumentException.class, () -> new RecoveryTokenCipher("AAAA"));
    }
}
