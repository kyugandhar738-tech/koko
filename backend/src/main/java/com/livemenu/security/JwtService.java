package com.livemenu.security;

import com.livemenu.config.LiveMenuProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(LiveMenuProperties properties) {
        String secret = properties.jwtSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET must be set and at least 32 bytes long");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = properties.jwtExpirationMs();
    }

    public String generateToken(UUID ownerId, UUID restaurantId, String email, int tokenVersion) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .subject(ownerId.toString())
                .claim("restaurantId", restaurantId.toString())
                .claim("email", email)
                .claim("tv", tokenVersion)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    public OwnerPrincipal parseToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            UUID ownerId = UUID.fromString(claims.getSubject());
            UUID restaurantId = UUID.fromString(claims.get("restaurantId", String.class));
            String email = claims.get("email", String.class);
            Integer tv = claims.get("tv", Integer.class);
            int tokenVersion = tv != null ? tv : 0;
            return new OwnerPrincipal(ownerId, restaurantId, email, tokenVersion);
        } catch (JwtException | IllegalArgumentException ex) {
            return null;
        }
    }
}
