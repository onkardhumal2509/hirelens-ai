package com.hirelens.ai.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "password_reset_tokens")
public class PasswordResetToken {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true)
	private String token;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id")
	private AppUser user;

	@Column(nullable = false)
	private Instant expiresAt;

	protected PasswordResetToken() {
	}

	public PasswordResetToken(String token, AppUser user, Instant expiresAt) {
		this.token = token;
		this.user = user;
		this.expiresAt = expiresAt;
	}

	public AppUser getUser() { return user; }
	public Instant getExpiresAt() { return expiresAt; }
	public String getToken() { return token; }
}
