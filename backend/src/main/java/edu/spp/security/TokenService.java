package edu.spp.security;
import edu.spp.service.ApiException;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;

@Component
public class TokenService {
    private final SecretKey key;
    public TokenService(@Value("${app.jwt-secret}") String secret) {
        if(secret.getBytes(StandardCharsets.UTF_8).length<32) throw new IllegalArgumentException("JWT_SECRET must contain at least 32 bytes");
        key=Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
    public String issue(Map<String,Object> u) { return Jwts.builder().subject(u.get("id").toString()).claim("role",u.get("role")).claim("tv",u.get("token_version")).issuedAt(new Date()).expiration(Date.from(Instant.now().plusSeconds(1800))).signWith(key,Jwts.SIG.HS256).compact(); }
    public Claims parse(String token) {
        try { return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload(); }
        catch(JwtException|IllegalArgumentException e) { throw new ApiException(401,"UNAUTHORIZED","Please sign in again"); }
    }
}
