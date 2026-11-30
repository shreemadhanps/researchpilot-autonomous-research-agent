package com.shreemadhan.researchassistant.integration;

import com.shreemadhan.researchassistant.exception.ApiException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/** Extracts plain text from an uploaded PDF using Apache PDFBox. */
@Component
public class PdfTextExtractor {

    /** Text extracted from a PDF plus its page count. */
    public record PdfText(String text, int pages, String titleFromMetadata) {
    }

    public PdfText extract(byte[] bytes) {
        if (bytes == null || bytes.length < 5 || !new String(bytes, 0, 5).startsWith("%PDF")) {
            throw ApiException.badRequest("The file is not a valid PDF");
        }
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            if (doc.isEncrypted()) {
                throw ApiException.badRequest("Encrypted / password protected PDFs are not supported");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setEndPage(Math.min(doc.getNumberOfPages(), 60)); // first 60 pages are enough
            String text = stripper.getText(doc);
            if (text == null || text.trim().length() < 50) {
                throw ApiException.badRequest("No readable text found in the PDF (is it a scanned image?)");
            }
            String metaTitle = doc.getDocumentInformation() == null ? null : doc.getDocumentInformation().getTitle();
            return new PdfText(text, doc.getNumberOfPages(), metaTitle);
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.badRequest("Could not read the PDF: " + e.getMessage());
        }
    }
}
