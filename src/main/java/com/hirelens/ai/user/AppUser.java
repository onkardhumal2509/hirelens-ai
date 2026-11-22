package com.hirelens.ai.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "app_users")
public class AppUser {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true)
	private String email;

	@Column
	private String passwordHash;

	@Column(nullable = false)
	private String name;

	@Column(nullable = false)
	private boolean enabled = true;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private AuthProvider provider = AuthProvider.LOCAL;

	@Column(nullable = false)
	private Instant createdAt = Instant.now();

	protected AppUser() {
	}

	public AppUser(String email, String passwordHash, String name, AuthProvider provider) {
		this.email = email.trim().toLowerCase();
		this.passwordHash = passwordHash;
		this.name = name.trim();
		this.provider = provider;
	}

	public Long getId() { return id; }
	public String getEmail() { return email; }
	public String getPasswordHash() { return passwordHash; }
	public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public boolean isEnabled() { return enabled; }
	public AuthProvider getProvider() { return provider; }
	public Instant getCreatedAt() { return createdAt; }

	public enum AuthProvider {
		LOCAL,
		GOOGLE
	}
}
