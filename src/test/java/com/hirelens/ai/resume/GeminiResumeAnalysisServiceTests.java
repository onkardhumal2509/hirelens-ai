package com.hirelens.ai.resume;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.test.web.client.MockRestServiceServer;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class GeminiResumeAnalysisServiceTests {
    @Test
    void reportsMissingGeminiConfigurationWithoutCallingTheNetwork() {
        GeminiResumeAnalysisService service = new GeminiResumeAnalysisService(
                RestClient.builder(), new ObjectMapper(), "", "gemini-3.5-flash-lite");

        ResumeAnalysisException exception = assertThrows(ResumeAnalysisException.class,
                () -> service.analyze("resume text", ""));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatus());
    }

    @Test
    void parsesStructuredGeminiAnalysisResponse() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("resume text")))
                .andRespond(withSuccess("""
                        {"candidates":[{"content":{"parts":[{"text":"{\\"overallScore\\":87,\\"summary\\":\\"Clear impact\\",\\"roleFit\\":\\"Strong fit\\",\\"skills\\":[\\"Java\\"],\\"strengths\\":[\\"Ownership\\"],\\"improvementSuggestions\\":[\\"Add metrics\\"],\\"matchedSkills\\":[\\"Java\\"],\\"missingSkills\\":[\\"SQL\\"]}"}]}}]}
                        """, MediaType.APPLICATION_JSON));
        GeminiResumeAnalysisService service = new GeminiResumeAnalysisService(
                builder, new ObjectMapper(), "test-key", "gemini-3.5-flash-lite");

        ResumeAnalysisResponse result = service.analyze("resume text", "");

        assertEquals(87, result.overallScore());
        assertEquals("Clear impact", result.summary());
        assertEquals("Strong fit", result.roleFit());
        assertEquals(java.util.List.of("Java"), result.skills());
        assertEquals(java.util.List.of("SQL"), result.missingSkills());
        server.verify();
    }

    @Test
    void rejectsMalformedGeminiAnalysisResponse() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andRespond(withSuccess("""
                        {"candidates":[{"content":{"parts":[{"text":"{\\"overallScore\\":140,\\"summary\\":\\"Too high\\",\\"roleFit\\":\\"Unknown\\",\\"skills\\":[],\\"strengths\\":[],\\"improvementSuggestions\\":[],\\"matchedSkills\\":[],\\"missingSkills\\":[]}"}]}}]}
                        """, MediaType.APPLICATION_JSON));
        GeminiResumeAnalysisService service = new GeminiResumeAnalysisService(
                builder, new ObjectMapper(), "test-key", "gemini-3.5-flash-lite");

        ResumeAnalysisException exception = assertThrows(ResumeAnalysisException.class,
                () -> service.analyze("resume text", ""));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatus());
        assertTrue(exception.getMessage().contains("incomplete analysis"));
        server.verify();
    }

    @Test
    void explainsGeminiServiceUnavailableWithoutMisdiagnosingTheApiKey() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        GeminiResumeAnalysisService service = new GeminiResumeAnalysisService(
                builder, new ObjectMapper(), "test-key", "gemini-3.5-flash-lite");

        ResumeAnalysisException exception = assertThrows(ResumeAnalysisException.class,
                () -> service.analyze("resume text", ""));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatus());
        assertEquals("Gemini is temporarily unavailable. Please try again in a few minutes.",
        		exception.getMessage());
        server.verify();
    }
}
