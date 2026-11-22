package com.hirelens.ai.resume;

import org.springframework.http.HttpStatus;

public class ResumeAnalysisException extends RuntimeException {
	private final HttpStatus status;

	public ResumeAnalysisException(HttpStatus status, String message) {
		super(message);
		this.status = status;
	}

	public ResumeAnalysisException(HttpStatus status, String message, Throwable cause) {
		super(message, cause);
		this.status = status;
	}

	public HttpStatus getStatus() {
		return status;
	}
}
