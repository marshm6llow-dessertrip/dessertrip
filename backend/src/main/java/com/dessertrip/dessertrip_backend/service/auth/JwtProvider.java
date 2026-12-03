package com.dessertrip.dessertrip_backend.service.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/** 로그인 토큰(access token) 발급/검증. refresh token 은 사용하지 않는다. */
@Component
public class JwtProvider {

    private final SecretKey key;
    private final long accessSeconds;

    public JwtProvider(@Value("${app.jwt.secret}") String secret,
                       @Value("${app.jwt.access-expiration-seconds:604800}") long accessSeconds) {
        // HS256: 비밀키는 32바이트(영문 32자) 이상이어야 한다.
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessSeconds = accessSeconds;
    }

    public String createAccessToken(Integer userId) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .issuedAt(now)
                .expiration(new Date(now.getTime() + accessSeconds * 1000))
                .signWith(key)
                .compact();
    }

    /** 검증에 실패하면 JwtException 이 발생한다. */
    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    public long getAccessSeconds() { return accessSeconds; }
}
