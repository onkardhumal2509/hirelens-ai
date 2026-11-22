package com.hirelens.ai.resume;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResumeAnalysisRepository extends JpaRepository<ResumeAnalysisEntity, Long> {
	Page<ResumeAnalysisEntity> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
}
