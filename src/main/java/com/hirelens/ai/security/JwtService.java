package com.hirelens.ai.security;

import com.hirelens.ai.user.AppUser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {
	private final SecretKey key;
	private final long expirationMs;

	public JwtService(
			@Value("${hirelens.jwt.secret:change-this-development-jwt-secret-at-least-32-characters}") String secret,
			@Value("${hirelens.jwt.expiration-ms:86400000}") long expirationMs) {
		this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
		this.expirationMs = expirationMs;
	}

	public String generateToken(AppUser user) {
		Date now = new Date();
		return Jwts.builder()
				.subject(user.getEmail())
				.claim("name", user.getName())
				.claim("provider", user.getProvider().name())
				.issuedAt(now)
				.expiration(new Date(now.getTime() + expirationMs))
				.signWith(key)
				.compact();
	}

	public String extractEmail(String token) {
		return Jwts.parser().verifyWith(key).build()
				.parseSignedClaims(token).getPayload().getSubject();
	}

	public boolean isValid(String token) {
		try {
			extractEmail(token);
			return true;
		} catch (RuntimeException exception) {
			return false;
		}
	}
}
