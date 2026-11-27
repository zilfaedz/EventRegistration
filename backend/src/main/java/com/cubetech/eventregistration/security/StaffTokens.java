package com.cubetech.eventregistration.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Clock;
import java.time.Duration;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class StaffTokens {
    private static final String ISSUER = "event-registration";
    private static final String AUDIENCE = "event-registration-staff";
    private static final Duration LIFETIME = Duration.ofMinutes(30);

    private final SecretKey key;
    private final Clock clock;

    public StaffTokens(@Value("${app.jwt-secret}") String secret, Clock clock) {
        byte[] bytes = Decoders.BASE64.decode(secret);
        if (bytes.length != 32) {
            throw new IllegalArgumentException("JWT_SECRET must encode exactly 32 random bytes.");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.clock = clock;
    }

    public String issue(StaffPrincipal staff) {
        var now = clock.instant();
        return Jwts.builder().issuer(ISSUER).audience().add(AUDIENCE).and()
            .subject(staff.username()).claim("staffId", staff.id())
            .issuedAt(Date.from(now)).expiration(Date.from(now.plus(LIFETIME)))
            .signWith(key, Jwts.SIG.HS256).compact();
    }

    public StaffPrincipal verify(String token) {
        var claims = Jwts.parser().verifyWith(key).requireIssuer(ISSUER).requireAudience(AUDIENCE)
            .clock(() -> Date.from(clock.instant())).build().parseSignedClaims(token).getPayload();
        Long id = claims.get("staffId", Long.class);
        String username = claims.getSubject();
        if (id == null || id <= 0 || username == null || claims.getExpiration() == null) {
            throw new IllegalArgumentException("Invalid token claims");
        }
        return new StaffPrincipal(id, username);
    }
}
