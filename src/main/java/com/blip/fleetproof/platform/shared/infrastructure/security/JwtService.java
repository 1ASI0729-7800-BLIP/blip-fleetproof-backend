package com.blip.fleetproof.platform.shared.infrastructure.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class JwtService {
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final byte[] secret;
    private final long expirationSeconds;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.expiration-seconds:3600}") long expirationSeconds) {
        if (secret == null || secret.length() < 32) throw new IllegalStateException("APP_JWT_SECRET must contain at least 32 characters");
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.expirationSeconds = expirationSeconds;
    }

    public IssuedToken issue(Long userId, String email) {
        var now = Instant.now();
        var header = encode(Map.of("alg", "HS256", "typ", "JWT"));
        var payload = new LinkedHashMap<String, Object>();
        payload.put("sub", userId.toString());
        payload.put("email", email);
        payload.put("iat", now.getEpochSecond());
        payload.put("exp", now.plusSeconds(expirationSeconds).getEpochSecond());
        var encodedPayload = encode(payload);
        var unsigned = header + "." + encodedPayload;
        return new IssuedToken(unsigned + "." + sign(unsigned), expirationSeconds);
    }

    public TokenClaims verify(String token) {
        try {
            var parts = token.split("\\.");
            if (parts.length != 3) throw new IllegalArgumentException("Invalid token");
            var expected = sign(parts[0] + "." + parts[1]);
            if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8)))
                throw new IllegalArgumentException("Invalid token signature");
            Map<String, Object> payload = objectMapper.readValue(DECODER.decode(parts[1]), new TypeReference<>() {});
            var expiresAt = ((Number) payload.get("exp")).longValue();
            if (Instant.now().getEpochSecond() >= expiresAt) throw new IllegalArgumentException("Token expired");
            return new TokenClaims(Long.valueOf(payload.get("sub").toString()), payload.get("email").toString(), expiresAt);
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid or expired access token", exception);
        }
    }

    private String encode(Object value) {
        try {
            return ENCODER.encodeToString(objectMapper.writeValueAsBytes(value));
        } catch (Exception exception) {
            throw new IllegalStateException("Token could not be generated", exception);
        }
    }

    private String sign(String content) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return ENCODER.encodeToString(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("Token could not be signed", exception);
        }
    }

    public record IssuedToken(String value, long expiresIn) {}
    public record TokenClaims(Long userId, String email, long expiresAt) {}
}
