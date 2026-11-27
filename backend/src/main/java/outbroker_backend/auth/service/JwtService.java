
package outbroker_backend.auth.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import outbroker_backend.user.entity.User;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Service
public class JwtService {

    private static final String TOKEN_TYPE_CLAIM = "tokenType";
    private static final String ACCESS_TOKEN = "ACCESS";
    private static final String REFRESH_TOKEN = "REFRESH";

    @Value("${application.security.jwt.secret-key}")
    private String secretKey;

    @Value("${application.security.jwt.expiration}")
    private long jwtExpiration;

    @Value("${application.security.jwt.refresh-token.expiration}")
    private long refreshExpiration;

    public String extractPhoneNumber(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public <T> T extractClaim(
            String token,
            Function<Claims, T> claimsResolver
    ) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    public String generateToken(User user) {
        return generateToken(new HashMap<>(), user);
    }

    public String generateToken(
            Map<String, Object> extraClaims,
            User user
    ) {
        return buildToken(
                extraClaims,
                user,
                jwtExpiration,
                ACCESS_TOKEN
        );
    }

    public String generateRefreshToken(User user) {
        return buildToken(
                new HashMap<>(),
                user,
                refreshExpiration,
                REFRESH_TOKEN
        );
    }

    private String buildToken(
            Map<String, Object> extraClaims,
            User user,
            long expiration,
            String tokenType
    ) {
        Map<String, Object> claims = new HashMap<>(extraClaims);

        claims.put("role", user.getRole().name());
        claims.put("userId", user.getId().toString());
        claims.put(TOKEN_TYPE_CLAIM, tokenType);

        long now = System.currentTimeMillis();

        return Jwts.builder()
                .claims(claims)
                .subject(user.getPhoneNumber())
                .issuedAt(new Date(now))
                .expiration(new Date(now + expiration))
                .signWith(getSignInKey())
                .compact();
    }

    public boolean isTokenValid(String token, User user) {
        final Claims claims = extractAllClaims(token);

        String phoneNumber = claims.getSubject();
        String tokenType = claims.get(
                TOKEN_TYPE_CLAIM,
                String.class
        );

        return ACCESS_TOKEN.equals(tokenType)
                && phoneNumber != null
                && phoneNumber.equals(user.getPhoneNumber())
                && !isTokenExpired(token);
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSignInKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey getSignInKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public long getRefreshExpiration() {
        return refreshExpiration;
    }
}
