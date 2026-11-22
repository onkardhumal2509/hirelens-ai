package com.hirelens.ai.user;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayOutputStream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirelens.ai.resume.GeminiResumeAnalysisService;
import com.hirelens.ai.resume.ResumeAnalysisRepository;
import com.hirelens.ai.resume.ResumeAnalysisResponse;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
        "hirelens.mail.from=hirelens-test@example.com",
        "hirelens.app.base-url=http://localhost:8080"
})
@AutoConfigureMockMvc
class AuthFlowTests {
    private static final Pattern RESET_TOKEN_PATTERN = Pattern.compile("resetToken=(\\S+)");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private AppUserRepository userRepository;
    @Autowired
    private PasswordResetTokenRepository resetTokenRepository;
    @Autowired
    private ResumeAnalysisRepository analysisRepository;
    @MockitoBean
    private JavaMailSender mailSender;
    @MockitoBean
    private GeminiResumeAnalysisService analysisService;

    @BeforeEach
    void clearDatabaseAndMocks() {
        analysisRepository.deleteAll();
        resetTokenRepository.deleteAll();
        userRepository.deleteAll();
        reset(mailSender, analysisService);
    }

    @Test
    void registersAndLogsInWithNormalizedEmailAndRejectsBadCredentials() throws Exception {
        MvcResult registration = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":" Test User ","email":"TEST@Example.com","password":"old-password"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        assertNotNull(tokenFrom(registration));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"TEST@example.com","password":"old-password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"test@example.com","password":"wrong-password"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void resetLinkEmailResetsPasswordAndTokenCanOnlyBeUsedOnce() throws Exception {
        register("reset@example.com", "old-password");

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"RESET@example.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(containsString("will be sent")));

        org.mockito.ArgumentCaptor<SimpleMailMessage> messageCaptor =
                org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        org.mockito.Mockito.verify(mailSender).send(messageCaptor.capture());
        SimpleMailMessage message = messageCaptor.getValue();
        assertNotNull(message.getTo());
        org.junit.jupiter.api.Assertions.assertEquals("reset@example.com", message.getTo()[0]);
        assertNotNull(message.getText());
        Matcher matcher = RESET_TOKEN_PATTERN.matcher(message.getText());
        org.junit.jupiter.api.Assertions.assertTrue(matcher.find());
        String resetToken = matcher.group(1);
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AuthController.ResetPasswordRequest(resetToken, "new-password"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password updated."));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"reset@example.com","password":"old-password"}
                                """))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"reset@example.com","password":"new-password"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AuthController.ResetPasswordRequest(resetToken, "another-password"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reportsEmailDeliveryFailureInsteadOfClaimingResetInstructionsWereSent() throws Exception {
        register("mail-failure@example.com", "old-password");
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"mail-failure@example.com"}
                                """))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(containsString("Check the SMTP settings")));

        org.junit.jupiter.api.Assertions.assertEquals(0, resetTokenRepository.count());
    }

    @Test
    void keepsForgotPasswordResponseGenericForUnknownEmails() throws Exception {
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"unknown@example.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(containsString("If an account exists")));

        org.mockito.Mockito.verifyNoInteractions(mailSender);
    }

    @Test
    void savesListsAndDeletesAnalysesOnlyForTheirOwner() throws Exception {
        String ownerToken = register("owner@example.com", "owner-password");
        String otherToken = register("other@example.com", "other-password");
        ResumeAnalysisResponse analysis = new ResumeAnalysisResponse(
                82, "Strong resume", "Good fit", java.util.List.of("Java"), java.util.List.of("Delivery"),
                java.util.List.of("Add metrics"), java.util.List.of("Java"), java.util.List.of());
        when(analysisService.analyze(anyString(), anyString())).thenReturn(analysis);

        MockMultipartFile resume = new MockMultipartFile(
                "resume", "resume.pdf", "application/pdf", createPdf());
        mockMvc.perform(multipart("/api/resumes/analyze")
                        .file(resume)
                        .param("jobDescription", "Java engineer")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallScore").value(82));
        org.mockito.ArgumentCaptor<String> resumeTextCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(analysisService).analyze(resumeTextCaptor.capture(), anyString());
        org.junit.jupiter.api.Assertions.assertTrue(resumeTextCaptor.getValue().contains("Java experience"));

        MvcResult history = mockMvc.perform(get("/api/resumes/history")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].fileName").value("resume.pdf"))
                .andExpect(jsonPath("$.content[0].analysis.overallScore").value(82))
                .andReturn();
        long analysisId = objectMapper.readTree(history.getResponse().getContentAsString())
                .path("content").path(0).path("id").asLong();

        mockMvc.perform(delete("/api/resumes/history/{id}", analysisId)
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/resumes/history/{id}", analysisId)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/resumes/history")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    private String register(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AuthController.RegisterRequest("Test User", email, password))))
                .andExpect(status().isCreated())
                .andReturn();
        return tokenFrom(result);
    }

    private String tokenFrom(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("token").asText();
    }

    private byte[] createPdf() throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700);
                content.showText("Java experience");
                content.endText();
            }
            document.save(output);
            return output.toByteArray();
        }
    }
}
