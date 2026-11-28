package com.asfia.walletSystem.security;

import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;

@Service
public class JwtService {

        private final SecretKey signingKey;
        private final long expirationMs;

        public JwtService(
                @Value("${jwt.secret}") String secret,
                @Value("${jwt.expiration-ms}") long expirationMs) {
            this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
            this.expirationMs = expirationMs;
        }

        public String generateToken(UserDetails userDetails) {
            Date now = new Date();
            Date expiry = new Date(now.getTime() + expirationMs);

            return Jwts.builder()
                    .subject(userDetails.getUsername())
                    .issuedAt(now)
                    .expiration(expiry)
                    .signWith(signingKey)
                    .compact();
        }

        public String extractUsername(String token) {
            return extractAllClaims(token).getSubject();
        }

        public boolean isTokenValid(String token,
                                    UserDetails userDetails) {
            try {
                String username = extractUsername(token);
                return username.equals(userDetails.getUsername()) && !isTokenExpired(token);
            } catch (Exception ex) {
                return false;
            }
        }

        private boolean isTokenExpired(String token) {
            return extractAllClaims(token).getExpiration().before(new Date());
        }

        private Claims extractAllClaims(String token) {
            return Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        }
    }

