package com.hirelens.ai.resume;

import com.hirelens.ai.user.AppUser;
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
@Table(name = "resume_analyses")
public class ResumeAnalysisEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id")
	private AppUser user;

	@Column(nullable = false)
	private String originalFileName;

	@Column(columnDefinition = "TEXT")
	private String jobDescription;

	@Column(columnDefinition = "TEXT", nullable = false)
	private String resultJson;

	@Column(nullable = false)
	private Instant createdAt = Instant.now();

	protected ResumeAnalysisEntity() {
	}

	public ResumeAnalysisEntity(AppUser user, String originalFileName, String jobDescription, String resultJson) {
		this.user = user;
		this.originalFileName = originalFileName;
		this.jobDescription = jobDescription;
		this.resultJson = resultJson;
	}

	public Long getId() { return id; }
	public AppUser getUser() { return user; }
	public String getOriginalFileName() { return originalFileName; }
	public String getJobDescription() { return jobDescription; }
	public String getResultJson() { return resultJson; }
	public Instant getCreatedAt() { return createdAt; }
}
