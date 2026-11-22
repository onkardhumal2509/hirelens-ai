package com.hirelens.ai.resume;

import java.io.IOException;
import java.security.Principal;
import java.time.Instant;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirelens.ai.user.AppUser;
import com.hirelens.ai.user.AppUserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/resumes")
public class ResumeAnalysisController {
	private final ResumeTextExtractor textExtractor;
	private final GeminiResumeAnalysisService analysisService;
	private final ResumeAnalysisRepository analysisRepository;
	private final AppUserRepository userRepository;
	private final ObjectMapper objectMapper;

	public ResumeAnalysisController(ResumeTextExtractor textExtractor, GeminiResumeAnalysisService analysisService,
			ResumeAnalysisRepository analysisRepository, AppUserRepository userRepository,
			ObjectMapper objectMapper) {
		this.textExtractor = textExtractor;
		this.analysisService = analysisService;
		this.analysisRepository = analysisRepository;
		this.userRepository = userRepository;
		this.objectMapper = objectMapper;
	}

	@PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResumeAnalysisResponse analyze(
			@RequestPart("resume") MultipartFile resume,
			@RequestParam(name = "jobDescription", required = false) String jobDescription,
			Principal principal) throws IOException {
		if (resume.isEmpty()) {
			throw new ResumeAnalysisException(HttpStatus.BAD_REQUEST, "Choose a PDF resume to upload.");
		}
		String resumeText = textExtractor.extractPdfText(resume.getBytes());
		ResumeAnalysisResponse result = analysisService.analyze(resumeText, jobDescription);
		if (principal != null) {
			userRepository.findByEmail(principal.getName())
					.ifPresent(user -> saveAnalysis(user, resume.getOriginalFilename(), jobDescription, result));
		}
		return result;
	}

	private void saveAnalysis(AppUser user, String fileName, String jobDescription, ResumeAnalysisResponse result) {
		try {
			analysisRepository.save(new ResumeAnalysisEntity(
					user,
					fileName == null ? "resume.pdf" : fileName,
					jobDescription,
					objectMapper.writeValueAsString(result)));
		} catch (JsonProcessingException exception) {
			throw new ResumeAnalysisException(HttpStatus.INTERNAL_SERVER_ERROR,
					"The analysis was completed but could not be saved.", exception);
		}
	}

	@GetMapping("/history")
	public Page<ResumeHistoryItem> history(
			Principal principal,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		AppUser user = requireUser(principal);
		int safeSize = Math.max(1, Math.min(size, 50));
		return analysisRepository.findByUserIdOrderByCreatedAtDesc(user.getId(), PageRequest.of(page, safeSize))
				.map(entity -> new ResumeHistoryItem(
						entity.getId(),
						entity.getOriginalFileName(),
						entity.getCreatedAt(),
						parseStoredResult(entity.getResultJson())));
	}

	@DeleteMapping("/history/{id}")
	public ResponseEntity<Void> deleteHistory(@PathVariable Long id, Principal principal) {
		AppUser user = requireUser(principal);
		ResumeAnalysisEntity entity = analysisRepository.findById(id).orElse(null);
		if (entity == null || !entity.getUser().getId().equals(user.getId())) {
			return ResponseEntity.notFound().build();
		}
		analysisRepository.delete(entity);
		return ResponseEntity.noContent().build();
	}

	private AppUser requireUser(Principal principal) {
		if (principal == null) {
			throw new ResumeAnalysisException(HttpStatus.UNAUTHORIZED, "Sign in required.");
		}
		return userRepository.findByEmail(principal.getName())
				.orElseThrow(() -> new ResumeAnalysisException(HttpStatus.UNAUTHORIZED, "Sign in required."));
	}

	private ResumeAnalysisResponse parseStoredResult(String json) {
		try {
			return objectMapper.readValue(json, ResumeAnalysisResponse.class);
		} catch (JsonProcessingException exception) {
			throw new ResumeAnalysisException(HttpStatus.INTERNAL_SERVER_ERROR,
					"Saved analysis data could not be read.", exception);
		}
	}

	@ExceptionHandler(ResumeAnalysisException.class)
	public ResponseEntity<ApiError> handleAnalysisException(ResumeAnalysisException exception) {
		return ResponseEntity.status(exception.getStatus()).body(new ApiError(exception.getMessage()));
	}

	public record ApiError(String message) {
	}

	public record ResumeHistoryItem(
			Long id,
			String fileName,
			Instant createdAt,
			ResumeAnalysisResponse analysis) {
	}
}
