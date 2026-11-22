package com.hirelens.ai.resume;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ResumeTextExtractorTests {
	private final ResumeTextExtractor extractor = new ResumeTextExtractor();

	@Test
	void extractsSelectablePdfText() throws IOException {
		byte[] pdf = createPdf("Java and Spring Boot experience");

		String extracted = extractor.extractPdfText(pdf);

		assertTrue(extracted.contains("Java and Spring Boot experience"));
	}

	@Test
	void rejectsNonPdfContent() {
		ResumeAnalysisException exception = assertThrows(ResumeAnalysisException.class,
				() -> extractor.extractPdfText("not a pdf".getBytes(StandardCharsets.UTF_8)));

		assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
	}

	@Test
	void rejectsEmptyPdf() {
		ResumeAnalysisException exception = assertThrows(ResumeAnalysisException.class,
				() -> extractor.extractPdfText(new byte[0]));

		assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
	}

	private byte[] createPdf(String text) throws IOException {
		try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
			PDPage page = new PDPage();
			document.addPage(page);
			try (PDPageContentStream content = new PDPageContentStream(document, page)) {
				content.beginText();
				content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
				content.newLineAtOffset(50, 700);
				content.showText(text);
				content.endText();
			}
			document.save(output);
			return output.toByteArray();
		}
	}
}
