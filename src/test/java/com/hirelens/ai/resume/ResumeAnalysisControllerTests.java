package com.hirelens.ai.resume;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ResumeAnalysisControllerTests {
	@Autowired
	private MockMvc mockMvc;

	@Test
	void servesTheAnalyzerPageWithoutAuthentication() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().isOk());
		mockMvc.perform(get("/index.html"))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("HireLens AI")));
	}

	@Test
	void requiresAuthenticationAndCsrfForResumeAnalysis() throws Exception {
		MockMultipartFile resume = new MockMultipartFile("resume", "resume.pdf", "application/pdf",
				"not a pdf".getBytes());

		mockMvc.perform(multipart("/api/resumes/analyze").file(resume).with(csrf()))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(multipart("/api/resumes/analyze").file(resume).with(user("test-user")).with(csrf()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("The uploaded file is not a valid PDF."));
	}
}
