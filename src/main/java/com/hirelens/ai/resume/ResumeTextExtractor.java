package com.hirelens.ai.resume;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class ResumeTextExtractor {
	private static final int MAX_PDF_PAGES = 100;
	private static final int MAX_EXTRACTED_CHARACTERS = 40_000;

	public String extractPdfText(byte[] file) {
		if (file == null || file.length == 0) {
			throw new ResumeAnalysisException(HttpStatus.BAD_REQUEST, "Choose a PDF resume to upload.");
		}
		if (!hasPdfHeader(file)) {
			throw new ResumeAnalysisException(HttpStatus.BAD_REQUEST, "The uploaded file is not a valid PDF.");
		}

		try (PDDocument document = Loader.loadPDF(file)) {
			if (document.getNumberOfPages() > MAX_PDF_PAGES) {
				throw new ResumeAnalysisException(HttpStatus.PAYLOAD_TOO_LARGE,
						"The PDF is too long. Upload a resume with 100 pages or fewer.");
			}
			String text = new PDFTextStripper().getText(document).trim();
			if (text.isBlank()) {
				throw new ResumeAnalysisException(HttpStatus.BAD_REQUEST,
						"No selectable text was found. Upload a text-based PDF rather than a scanned image.");
			}
			if (text.length() > MAX_EXTRACTED_CHARACTERS) {
				throw new ResumeAnalysisException(HttpStatus.PAYLOAD_TOO_LARGE,
						"The extracted resume is too long to analyze. Please upload a shorter PDF.");
			}
			return text;
		} catch (InvalidPasswordException exception) {
			throw new ResumeAnalysisException(HttpStatus.BAD_REQUEST,
					"This PDF is password-protected. Remove the password and try again.", exception);
		} catch (IOException exception) {
			throw new ResumeAnalysisException(HttpStatus.BAD_REQUEST,
					"The PDF could not be read. Check the file and try again.", exception);
		}
	}

	private boolean hasPdfHeader(byte[] file) {
		int headerLength = Math.min(file.length, 1024);
		return new String(file, 0, headerLength, StandardCharsets.ISO_8859_1).contains("%PDF-");
	}
}
