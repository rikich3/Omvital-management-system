package pe.omvital.oms.shared.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class JwtService {
    private final SecretKey key;
    private final long ttlHours;

    public JwtService(@Value("${oms.jwt.secret}") String secret, @Value("${oms.jwt.ttl-hours}") long ttlHours) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) throw new IllegalStateException("OMS_JWT_SECRET debe tener al menos 32 caracteres");
        this.key = Keys.hmacShaKeyFor(bytes);
        this.ttlHours = ttlHours;
    }

    public String issue(AuthUser u) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(u.username())
                .claim("uid", u.userId())
                .claim("name", u.displayName())
                .claim("role", u.roleName())
                .claim("perms", String.join(",", u.permissions()))
                .claim("all", u.allBranches())
                .claim("sede_id", u.sedeId())
                .claim("emp", u.employeeId())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttlHours, ChronoUnit.HOURS)))
                .signWith(key)
                .compact();
    }

    public AuthUser parse(String token) {
        Claims c = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        String perms = c.get("perms", String.class);
        Set<String> set = perms == null || perms.isBlank() ? Set.of() : new HashSet<>(Arrays.asList(perms.split(",")));
        Number emp = c.get("emp", Number.class);
        return new AuthUser(
                c.get("uid", Number.class).longValue(), c.getSubject(), c.get("name", String.class),
                c.get("role", String.class), Collections.unmodifiableSet(set),
                Boolean.TRUE.equals(c.get("all", Boolean.class)),
                c.get("sede_id", Number.class).longValue(), emp == null ? null : emp.longValue());
    }
}
