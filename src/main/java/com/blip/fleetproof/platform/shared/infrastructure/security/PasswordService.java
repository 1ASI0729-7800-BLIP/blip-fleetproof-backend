package com.blip.fleetproof.platform.shared.infrastructure.security;

import org.springframework.stereotype.Service;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

@Service
public class PasswordService {
    private static final int ITERATIONS = 210_000;
    private static final int KEY_LENGTH = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    public String encode(String password) {
        var salt = new byte[16];
        RANDOM.nextBytes(salt);
        return "pbkdf2$" + ITERATIONS + "$" + HexFormat.of().formatHex(salt) + "$" +
                HexFormat.of().formatHex(derive(password, salt, ITERATIONS));
    }

    public boolean matches(String password, String storedValue) {
        if (storedValue == null) return false;
        if (!storedValue.startsWith("pbkdf2$")) {
            return MessageDigest.isEqual(sha256(password).getBytes(StandardCharsets.UTF_8),
                    storedValue.getBytes(StandardCharsets.UTF_8));
        }
        try {
            var parts = storedValue.split("\\$");
            var iterations = Integer.parseInt(parts[1]);
            var salt = HexFormat.of().parseHex(parts[2]);
            var expected = HexFormat.of().parseHex(parts[3]);
            return MessageDigest.isEqual(expected, derive(password, salt, iterations));
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private byte[] derive(String password, byte[] salt, int iterations) {
        try {
            var specification = new PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(specification).getEncoded();
        } catch (Exception exception) {
            throw new IllegalStateException("Password could not be protected", exception);
        }
    }

    private String sha256(String password) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(password.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("Password could not be verified", exception);
        }
    }
}
