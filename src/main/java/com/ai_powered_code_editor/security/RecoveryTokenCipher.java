package com.ai_powered_code_editor.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** The outbox holds only authenticated ciphertext; the reset table holds a SHA-256 hash. */
@Component
public class RecoveryTokenCipher {
    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public RecoveryTokenCipher(@Value("${app.password-reset.mail-key}") String base64) {
        byte[] decoded = Base64.getDecoder().decode(base64);
        if (decoded.length != 32) throw new IllegalArgumentException("Mail key must be exactly 32 bytes");
        key = new SecretKeySpec(decoded, "AES");
    }

    public String encrypt(UUID tokenId, String raw) {
        byte[] iv = new byte[12];
        random.nextBytes(iv);
        byte[] encrypted = crypt(Cipher.ENCRYPT_MODE, tokenId, iv, raw.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + encrypted.length)
                .put(iv).put(encrypted).array());
    }

    public String decrypt(UUID tokenId, String value) {
        byte[] bytes = Base64.getDecoder().decode(value);
        if (bytes.length < 29) throw new IllegalArgumentException("Invalid encrypted payload");
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        byte[] iv = new byte[12];
        buffer.get(iv);
        byte[] encrypted = new byte[buffer.remaining()];
        buffer.get(encrypted);
        return new String(crypt(Cipher.DECRYPT_MODE, tokenId, iv, encrypted), StandardCharsets.UTF_8);
    }

    private byte[] crypt(int mode, UUID tokenId, byte[] iv, byte[] input) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, key, new GCMParameterSpec(128, iv));
            cipher.updateAAD(tokenId.toString().getBytes(StandardCharsets.UTF_8));
            return cipher.doFinal(input);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Recovery encryption operation failed", e);
        }
    }
}
